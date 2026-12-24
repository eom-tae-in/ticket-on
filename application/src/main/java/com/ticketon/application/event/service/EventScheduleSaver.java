package com.ticketon.application.event.service;

import com.ticketon.application.event.port.out.EventRepository;
import com.ticketon.application.event.port.out.EventScheduleRepository;
import com.ticketon.domain.event.Event;
import com.ticketon.domain.event.EventDate;
import com.ticketon.domain.event.EventDateMoved;
import com.ticketon.domain.event.EventPricesChanged;
import com.ticketon.domain.event.EventSchedule;
import com.ticketon.domain.event.EventSession;
import com.ticketon.domain.event.SessionAdded;
import com.ticketon.domain.event.SessionPriceAdjustment;
import com.ticketon.domain.event.SessionRemoved;
import com.ticketon.domain.event.SessionTimes;
import java.time.Instant;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 고친 일정을 저장하고 재고 · 가격에 알린다 — 운영진의 일정 편집({@link EventScheduleEditing})과 관리자가 승인한 연기 · 장소 변경이 함께 쓴다. <b>부르는
 * 유스케이스의 트랜잭션 안에서 돈다.</b> 행사 줄을 FOR UPDATE로 쥔 뒤에 부른다. 시간이 바뀐 회차를 누구에게 어떻게 알릴지는 까닭마다 달라 부르는 쪽이 한다.
 */
@Component
public class EventScheduleSaver {

    private final EventRepository eventRepository;
    private final EventScheduleRepository scheduleRepository;
    private final ApplicationEventPublisher eventPublisher;

    EventScheduleSaver(EventRepository eventRepository, EventScheduleRepository scheduleRepository, ApplicationEventPublisher eventPublisher) {
        this.eventRepository = eventRepository;
        this.scheduleRepository = scheduleRepository;
        this.eventPublisher = eventPublisher;
    }

    /**
     * 저장한 것.
     *
     * @param schedule    저장한 일정
     * @param movedBefore 날짜 · 시각이 바뀐 회차마다 바뀌기 전의 값. 비어 있던 종료 시각만 채운 회차는 없다
     */
    public record Saved(EventSchedule schedule, Map<Long, SessionTimes> movedBefore) {
    }

    /**
     * 일정의 회차마다 가리키는 날짜 · 시각과 가격 조정 — 고치기 전에 떠 두었다가 저장한 뒤와 견준다({@link #saveChanged}). 저장 전 회차(id 없음)는 빠진다.
     */
    public static Map<Long, SessionPlacement> placementsOf(EventSchedule schedule) {
        Map<Long, SessionPlacement> placements = new HashMap<>();
        for (EventDate eventDate : schedule.dates()) {
            if (eventDate.id().isEmpty()) {
                continue;
            }
            for (EventSession session : eventDate.sessions()) {
                session.id().ifPresent(sessionId -> placements.put(sessionId,
                        new SessionPlacement(eventDate.id().getAsLong(), schedule.timesOf(session), session.priceAdjustment())));
            }
        }
        return Map.copyOf(placements);
    }

    /** @param placementsBefore 고치기 전 일정({@link #placementsOf}) */
    @Transactional(propagation = Propagation.MANDATORY)
    public Saved save(Event event, EventSchedule edited, Map<Long, SessionPlacement> placementsBefore, Instant now) {
        long eventId = edited.eventId();
        EventSchedule saved = scheduleRepository.save(edited, now);
        eventRepository.save(event);
        Map<Long, SessionPlacement> placementsAfter = placementsOf(saved);
        placementsBefore.keySet().stream().filter(sessionId -> !placementsAfter.containsKey(sessionId)).sorted()
                .forEach(sessionId -> eventPublisher.publishEvent(new SessionRemoved(eventId, sessionId)));
        placementsAfter.keySet().stream().filter(sessionId -> !placementsBefore.containsKey(sessionId)).sorted()
                .forEach(sessionId -> eventPublisher.publishEvent(new SessionAdded(eventId, sessionId)));
        movedDates(eventId, placementsBefore, placementsAfter).forEach(eventPublisher::publishEvent);
        if (priceAdjustmentChanged(placementsBefore, placementsAfter)) {
            eventPublisher.publishEvent(new EventPricesChanged(eventId));
        }
        return new Saved(saved, movedSessions(placementsBefore, placementsAfter));
    }

    private static Map<Long, SessionTimes> movedSessions(Map<Long, SessionPlacement> before, Map<Long, SessionPlacement> after) {
        return before.entrySet().stream()
                .filter(entry -> after.containsKey(entry.getKey()))
                .filter(entry -> after.get(entry.getKey()).times().isMovedFrom(entry.getValue().times()))
                .collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, entry -> entry.getValue().times()));
    }

    /** 회차가 다른 날짜로 옮겨 가 원래 날짜가 일정에서 빠진 것 — 빠진 날짜 순. 회차가 남은 날짜에서 옮긴 것은 빠진 날짜가 없어 알리지 않는다. */
    private static List<EventDateMoved> movedDates(long eventId, Map<Long, SessionPlacement> before, Map<Long, SessionPlacement> after) {
        Set<Long> dateIdsAfter = after.values().stream().map(SessionPlacement::dateId).collect(Collectors.toSet());
        return before.entrySet().stream()
                .filter(entry -> after.containsKey(entry.getKey()))
                .filter(entry -> after.get(entry.getKey()).dateId() != entry.getValue().dateId())
                .filter(entry -> !dateIdsAfter.contains(entry.getValue().dateId()))
                .map(entry -> new EventDateMoved(eventId, entry.getValue().dateId(), after.get(entry.getKey()).dateId()))
                .distinct()
                .sorted(Comparator.comparingLong(EventDateMoved::retiredDateId))
                .toList();
    }

    /** 저장 전후에 함께 있는 회차의 가격 조정이 바뀌었는지. */
    private static boolean priceAdjustmentChanged(Map<Long, SessionPlacement> before, Map<Long, SessionPlacement> after) {
        return before.entrySet().stream()
                .filter(entry -> after.containsKey(entry.getKey()))
                .anyMatch(entry -> !after.get(entry.getKey()).priceAdjustment().equals(entry.getValue().priceAdjustment()));
    }

    /**
     * 회차 하나가 가리키는 날짜 · 시각과 가격 조정.
     *
     * @param dateId          회차가 속한 날짜의 id
     * @param times           회차의 날짜 · 시작 · 종료 시각
     * @param priceAdjustment 회차의 가격 조정
     */
    public record SessionPlacement(long dateId, SessionTimes times, SessionPriceAdjustment priceAdjustment) {

        public SessionPlacement {
            Objects.requireNonNull(times, "times");
            Objects.requireNonNull(priceAdjustment, "priceAdjustment");
        }
    }
}
