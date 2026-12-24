package com.ticketon.application.event.service;

import com.ticketon.application.account.port.out.StaffAccountRepository;
import com.ticketon.application.event.port.in.EventSalesResult;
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
import com.ticketon.domain.event.EventSchedule;
import com.ticketon.domain.organizer.StaffAction;
import com.ticketon.domain.organizer.StaffOperationTargetKind;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * 판매 중단 · 재개가 함께 쓰는 차례 — 권한 확인과 잠금({@link EventEditingLocks}) → 일정 읽기 → (도메인이 바꿈) → 저장 → 조작 기록. 부르는 유스케이스의
 * 트랜잭션 안에서 돈다.
 */
@Component
class EventSalesOperation {

    private final CheckStaffPermissionUseCase checkStaffPermissionUseCase;
    private final RecordStaffOperationUseCase recordStaffOperationUseCase;
    private final StaffAccountRepository staffAccountRepository;
    private final OrganizerRepository organizerRepository;
    private final EventRepository eventRepository;
    private final EventScheduleRepository scheduleRepository;
    private final Clock clock;

    EventSalesOperation(CheckStaffPermissionUseCase checkStaffPermissionUseCase, RecordStaffOperationUseCase recordStaffOperationUseCase,
            StaffAccountRepository staffAccountRepository, OrganizerRepository organizerRepository, EventRepository eventRepository,
            EventScheduleRepository scheduleRepository, Clock clock) {
        this.checkStaffPermissionUseCase = checkStaffPermissionUseCase;
        this.recordStaffOperationUseCase = recordStaffOperationUseCase;
        this.staffAccountRepository = staffAccountRepository;
        this.organizerRepository = organizerRepository;
        this.eventRepository = eventRepository;
        this.scheduleRepository = scheduleRepository;
        this.clock = clock;
    }

    /**
     * @param withoutSchedule 일정이 없을 때의 거절 — 회차 방식도 고르지 않은 작성 중 행사라 멈출 판매도 재개할 판매도 없다
     */
    EventSalesResult run(ActingStaff actingStaff, long eventId, StaffAction action, String summary, EventErrorCode withoutSchedule,
            SalesChange change) {
        StaffPermissionResult permission = EventEditingLocks.lockOrganizer(checkStaffPermissionUseCase, staffAccountRepository,
                organizerRepository, new CheckStaffPermissionQuery(actingStaff, action));
        Event event = EventEditingLocks.lockEvent(eventRepository, scheduleRepository, permission, eventId, clock);
        Instant now = clock.instant();
        EventSchedule schedule = scheduleRepository.findByEventId(eventId)
                .orElseThrow(() -> new RuleViolationException(withoutSchedule, "행사 " + eventId + " — 일정 없음"));

        change.apply(event, schedule, permission.staffAccountId(), now);
        eventRepository.save(event);
        recordStaffOperationUseCase.record(new RecordStaffOperationCommand(permission, StaffOperationTargetKind.EVENT, eventId,
                summary, now));
        return EventSalesResults.of(event, Optional.of(schedule), now);
    }

    /** 잠근 행사의 판매를 바꾸는 일. */
    @FunctionalInterface
    interface SalesChange {

        void apply(Event event, EventSchedule schedule, long staffAccountId, Instant now);
    }
}
