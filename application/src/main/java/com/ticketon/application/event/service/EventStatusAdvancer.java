package com.ticketon.application.event.service;

import com.ticketon.application.event.port.out.EventRepository;
import com.ticketon.application.event.port.out.EventScheduleRepository;
import com.ticketon.domain.event.Event;
import com.ticketon.domain.event.EventSchedule;
import java.time.Instant;
import java.util.Optional;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 행사 하나의 상태에 지금 시각을 반영한다 — 행사 하나가 트랜잭션 하나다({@link AdvanceEventStatusesService}). 행사 줄을 FOR UPDATE로 잠그고 다시 읽어
 * 판정하므로, 찾은 뒤 일정이 바뀌었거나 다른 흐름이 먼저 바꿨으면 그 값으로 판정한다. 행사 줄만 잠근다 — 운영진 계정 줄 · 주최자 줄은 기다리지 않는다.
 */
@Component
class EventStatusAdvancer {

    private final EventRepository eventRepository;
    private final EventScheduleRepository scheduleRepository;

    EventStatusAdvancer(EventRepository eventRepository, EventScheduleRepository scheduleRepository) {
        this.eventRepository = eventRepository;
        this.scheduleRepository = scheduleRepository;
    }

    /** 잠그지 않고 읽어 때가 됐는지만 본다 — 대부분의 행사는 바뀔 것이 없어, 매 분 모든 행사 줄을 잠그지 않게 한다. */
    @Transactional(readOnly = true)
    public boolean isDue(long eventId, Instant now) {
        Optional<Event> event = eventRepository.findById(eventId);
        return event.isPresent() && event.get().statusAt(scheduleOf(eventId), now) != event.get().status();
    }

    /** @return 상태가 바뀌었는지 */
    @Transactional
    public boolean advance(long eventId, Instant now) {
        Optional<Event> event = eventRepository.findByIdForUpdate(eventId);
        if (event.isEmpty() || !event.get().advanceByTime(scheduleOf(eventId), now)) {
            return false;
        }
        eventRepository.save(event.get());
        return true;
    }

    private EventSchedule scheduleOf(long eventId) {
        return scheduleRepository.findByEventId(eventId)
                .orElseThrow(() -> new IllegalStateException("판매를 시작한 행사에 일정이 없습니다: 행사 " + eventId));
    }
}
