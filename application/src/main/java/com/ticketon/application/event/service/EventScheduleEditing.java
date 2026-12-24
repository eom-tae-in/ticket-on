package com.ticketon.application.event.service;

import com.ticketon.application.account.port.out.StaffAccountRepository;
import com.ticketon.application.event.port.in.EventScheduleResult;
import com.ticketon.application.event.port.out.EventRepository;
import com.ticketon.application.event.port.out.EventScheduleRepository;
import com.ticketon.application.organizer.port.in.ActingStaff;
import com.ticketon.application.organizer.port.in.CheckStaffPermissionQuery;
import com.ticketon.application.organizer.port.in.CheckStaffPermissionUseCase;
import com.ticketon.application.organizer.port.in.RecordStaffOperationCommand;
import com.ticketon.application.organizer.port.in.RecordStaffOperationUseCase;
import com.ticketon.application.organizer.port.in.StaffPermissionResult;
import com.ticketon.application.organizer.port.out.OrganizerRepository;
import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.event.Event;
import com.ticketon.domain.event.EventErrorCode;
import com.ticketon.domain.event.EventDate;
import com.ticketon.domain.event.EventDateMoved;
import com.ticketon.domain.event.EventPricesChanged;
import com.ticketon.domain.event.EventSchedule;
import com.ticketon.domain.event.EventSession;
import com.ticketon.domain.event.SessionAdded;
import com.ticketon.domain.event.SessionPriceAdjustment;
import com.ticketon.domain.event.SessionRemoved;
import com.ticketon.domain.event.SessionTimeChanged;
import com.ticketon.domain.event.SessionTimes;
import com.ticketon.domain.organizer.StaffAction;
import com.ticketon.domain.organizer.StaffOperationTargetKind;
import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

/**
 * 일정 편집 흐름(회차 방식 선택, 날짜 · 회차 추가 · 수정 · 삭제, 날짜별 운영 시간, 출연, 회차 가격 조정)이 함께 쓰는 차례 — 위저드 2단계를 저장하는
 * 유스케이스마다 같은 잠금 순서 · 저장 · 알림 · 조작 기록을 쓰게 한곳에 둔다. 규칙(수정 범위, 회차 방식, 시각, 진행 단계 · 마지막 수정 시각)은
 * 행사({@link Event})가 갖는다.
 * <p>
 * <b>부르는 유스케이스의 트랜잭션 안에서 돈다.</b> 권한 확인 → 계정 줄(KEY SHARE) → 주최자 줄(KEY SHARE) → 권한 다시 확인 → 행사 줄(FOR UPDATE)
 * ({@link EventEditingLocks}) → 일정 읽기 → (도메인이 고침) → 바뀌었으면 일정 저장 → 행사 저장 → 알림 → 조작 기록. 같은 행사의 일정 저장은 행사
 * 줄에서 차례로 처리되므로, 두 운영진이 같은 날짜 · 시각의 회차를 거의 동시에 더하면 뒤의 추가는 앞의 회차를 읽고 막힌다. 일정 · 날짜 · 회차 줄은
 * 따로 잠그지 않는다.
 * <p>
 * <b>바뀐 것이 없으면</b>(자동 임시저장을 여러 번 해도) 저장도 알림도 기록도 하지 않는다.
 * <p>
 * <b>재고 · 가격에 알린다</b> — 저장 전후의 회차({@link SessionPlacement})를 견줘 같은 트랜잭션 안에서 발행한다. 듣는 쪽(재고 #54, 가격 #51)이
 * 같은 트랜잭션에서 처리하면 함께 커밋되거나 함께 되돌려진다 — 듣는 쪽이 막으면(가격을 적용해 0원이 되는 등) 그 저장도 되돌려진다.
 * <ul>
 *   <li>생긴 회차마다 {@link SessionAdded}, 지운 회차마다 {@link SessionRemoved}. 회차를 다른 날짜로 옮기는 것은 같은 회차라 이 둘을 보내지
 *       않는다.</li>
 *   <li>회차가 다른 날짜로 옮겨 가 원래 날짜가 일정에서 빠졌으면 {@link EventDateMoved} — 그 날짜를 묶은 묶음권 상품이 옮겨 간 날짜를 따라간다.</li>
 *   <li>남아 있는 회차의 날짜 · 시각이 바뀌었으면 회차마다 {@link SessionTimeChanged} — 표가 팔린 회차면 재고가 막는다.</li>
 *   <li>남아 있는 회차의 가격 조정이 바뀌었으면 {@link EventPricesChanged} 한 번 — 가격이 바뀐 가격으로 0원이 되는 가격이 없는지 본다.</li>
 * </ul>
 */
@Component
class EventScheduleEditing {

    private final CheckStaffPermissionUseCase checkStaffPermissionUseCase;
    private final RecordStaffOperationUseCase recordStaffOperationUseCase;
    private final StaffAccountRepository staffAccountRepository;
    private final OrganizerRepository organizerRepository;
    private final EventRepository eventRepository;
    private final EventScheduleRepository scheduleRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock;

    EventScheduleEditing(CheckStaffPermissionUseCase checkStaffPermissionUseCase,
            RecordStaffOperationUseCase recordStaffOperationUseCase, StaffAccountRepository staffAccountRepository,
            OrganizerRepository organizerRepository, EventRepository eventRepository, EventScheduleRepository scheduleRepository,
            ApplicationEventPublisher eventPublisher, Clock clock) {
        this.checkStaffPermissionUseCase = checkStaffPermissionUseCase;
        this.recordStaffOperationUseCase = recordStaffOperationUseCase;
        this.staffAccountRepository = staffAccountRepository;
        this.organizerRepository = organizerRepository;
        this.eventRepository = eventRepository;
        this.scheduleRepository = scheduleRepository;
        this.eventPublisher = eventPublisher;
        this.clock = clock;
    }

    /**
     * 권한을 확인하고 줄을 차례로 잠근 뒤 행사와 일정을 읽는다.
     *
     * @throws com.ticketon.domain.error.PermissionDeniedException 그 주최자의 운영진이 아니거나 주최자가 활동 중이 아니면
     * @throws com.ticketon.domain.error.NotFoundException         없거나 지운 행사, 다른 주최자의 행사면
     */
    LockedSchedule lock(ActingStaff actingStaff, long eventId) {
        StaffPermissionResult permission = EventEditingLocks.lockOrganizer(checkStaffPermissionUseCase, staffAccountRepository,
                organizerRepository, new CheckStaffPermissionQuery(actingStaff, StaffAction.EDIT_EVENT));
        Event event = EventEditingLocks.lockEvent(eventRepository, scheduleRepository, permission, eventId, clock);
        Instant now = clock.instant();
        return new LockedSchedule(permission, event, scheduleRepository.findByEventId(eventId), now);
    }

    /**
     * 일정이 있어야 하는 편집 — 줄을 잠가 읽고, 고치고, 바뀌었으면 저장 · 알림 · 기록한다.
     *
     * @throws RuleViolationException 회차 방식을 아직 고르지 않았으면({@link EventErrorCode#SESSION_MODE_NOT_CHOSEN}), 도메인이 막으면
     */
    EventScheduleResult edit(ActingStaff actingStaff, long eventId, ScheduleEdit edit) {
        LockedSchedule locked = lock(actingStaff, eventId);
        EventSchedule schedule = locked.requireSchedule();
        Map<Long, SessionPlacement> placementsBefore = placementsOf(schedule);
        Optional<String> summary = edit.apply(locked.event(), schedule, locked.now());
        if (summary.isEmpty()) {
            return ScheduleResults.of(schedule);
        }
        return saveChanged(locked, schedule, placementsBefore, summary.get());
    }

    /**
     * 일정의 회차마다 가리키는 날짜 · 시각과 가격 조정 — 고치기 전에 떠 두었다가 저장한 뒤와 견준다({@link #saveChanged}). 저장 전 회차(id 없음)는 빠진다.
     */
    static Map<Long, SessionPlacement> placementsOf(EventSchedule schedule) {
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

    /**
     * 바뀐 일정 · 행사를 저장하고, 재고 · 가격에 알리고(생기거나 지워진 회차, 옮겨 가 빠진 날짜, 바뀐 가격 조정), 조작 기록을 남긴다.
     *
     * @param placementsBefore 고치기 전 일정의 회차마다 가리키던 날짜와 가격 조정({@link #placementsOf})
     * @param summary          조작 기록 요약
     * @return 저장한 일정
     */
    EventScheduleResult saveChanged(LockedSchedule locked, EventSchedule edited, Map<Long, SessionPlacement> placementsBefore,
            String summary) {
        long eventId = locked.event().id().orElseThrow();
        EventSchedule saved = scheduleRepository.save(edited, locked.now());
        eventRepository.save(locked.event());
        Map<Long, SessionPlacement> placementsAfter = placementsOf(saved);
        placementsBefore.keySet().stream().filter(sessionId -> !placementsAfter.containsKey(sessionId)).sorted()
                .forEach(sessionId -> eventPublisher.publishEvent(new SessionRemoved(eventId, sessionId)));
        placementsAfter.keySet().stream().filter(sessionId -> !placementsBefore.containsKey(sessionId)).sorted()
                .forEach(sessionId -> eventPublisher.publishEvent(new SessionAdded(eventId, sessionId)));
        placementsBefore.keySet().stream().filter(placementsAfter::containsKey)
                .filter(sessionId -> placementsAfter.get(sessionId).times().isMovedFrom(placementsBefore.get(sessionId).times())).sorted()
                .forEach(sessionId -> eventPublisher.publishEvent(new SessionTimeChanged(eventId, sessionId)));
        movedDates(eventId, placementsBefore, placementsAfter).forEach(eventPublisher::publishEvent);
        if (priceAdjustmentChanged(placementsBefore, placementsAfter)) {
            eventPublisher.publishEvent(new EventPricesChanged(eventId));
        }
        recordStaffOperationUseCase.record(new RecordStaffOperationCommand(locked.permission(), StaffOperationTargetKind.EVENT, eventId,
                summary, locked.now()));
        return ScheduleResults.of(saved);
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
    record SessionPlacement(long dateId, SessionTimes times, SessionPriceAdjustment priceAdjustment) {

        SessionPlacement {
            Objects.requireNonNull(times, "times");
            Objects.requireNonNull(priceAdjustment, "priceAdjustment");
        }
    }

    /**
     * 잠그고 읽은 행사와 일정.
     *
     * @param permission 잠근 뒤 다시 확인한 권한 — 조작 기록에 남긴다
     * @param event      FOR UPDATE로 잠근 행사
     * @param schedule   행사의 일정. 회차 방식을 아직 고르지 않았으면 비어 있다
     * @param now        이 흐름의 지금 시각
     */
    record LockedSchedule(StaffPermissionResult permission, Event event, Optional<EventSchedule> schedule, Instant now) {

        LockedSchedule {
            Objects.requireNonNull(permission, "permission");
            Objects.requireNonNull(event, "event");
            Objects.requireNonNull(schedule, "schedule");
            Objects.requireNonNull(now, "now");
        }

        /**
         * 일정이 있어야 하는 편집의 일정.
         *
         * @throws RuleViolationException 회차 방식을 아직 고르지 않았으면({@link EventErrorCode#SESSION_MODE_NOT_CHOSEN})
         */
        EventSchedule requireSchedule() {
            return schedule.orElseThrow(() -> new RuleViolationException(EventErrorCode.SESSION_MODE_NOT_CHOSEN,
                    "행사 " + event.id().orElseThrow()));
        }
    }

    /** 잠그고 읽은 행사의 일정을 고치는 일 — 행사의 메서드를 부른다. */
    @FunctionalInterface
    interface ScheduleEdit {

        /** @return 바뀌었으면 조작 기록 요약, 바뀐 것이 없으면 빈 값 */
        Optional<String> apply(Event event, EventSchedule schedule, Instant now);
    }
}
