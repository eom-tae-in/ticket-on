package com.ticketon.application.eventchange.service;

import com.ticketon.application.account.port.out.StaffAccountRepository;
import com.ticketon.application.event.port.out.EventRepository;
import com.ticketon.application.event.port.out.EventScheduleRepository;
import com.ticketon.application.event.service.EventEditingLocks;
import com.ticketon.application.organizer.port.in.ActingStaff;
import com.ticketon.application.organizer.port.in.CheckStaffPermissionQuery;
import com.ticketon.application.organizer.port.in.CheckStaffPermissionUseCase;
import com.ticketon.application.organizer.port.in.RecordStaffOperationCommand;
import com.ticketon.application.organizer.port.in.RecordStaffOperationUseCase;
import com.ticketon.application.organizer.port.in.StaffPermissionResult;
import com.ticketon.application.organizer.port.out.OrganizerRepository;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.event.Event;
import com.ticketon.domain.event.EventErrorCode;
import com.ticketon.domain.event.EventSchedule;
import com.ticketon.domain.event.EventStatus;
import com.ticketon.domain.eventchange.EventChangeErrorCode;
import com.ticketon.domain.organizer.StaffAction;
import com.ticketon.domain.organizer.StaffOperationTargetKind;
import java.text.Normalizer;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * 판매를 시작한 행사에 조치하는 흐름이 함께 쓰는 차례 — 권한 확인과 잠금(계정 → 주최자 → 행사, {@link EventEditingLocks}), 일정 읽기, 조작 기록.
 * <b>부르는 유스케이스의 트랜잭션 안에서 돈다.</b>
 */
@Component
class EventChangeEditing {

    private final CheckStaffPermissionUseCase checkStaffPermissionUseCase;
    private final RecordStaffOperationUseCase recordStaffOperationUseCase;
    private final StaffAccountRepository staffAccountRepository;
    private final OrganizerRepository organizerRepository;
    private final EventRepository eventRepository;
    private final EventScheduleRepository scheduleRepository;
    private final Clock clock;

    EventChangeEditing(CheckStaffPermissionUseCase checkStaffPermissionUseCase, RecordStaffOperationUseCase recordStaffOperationUseCase,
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
     * 조치할 행사.
     *
     * @param staff      확인한 운영진 권한 — 조작 기록에 남긴다. 관리자가 대신 하면 비어 있고, 기록은 관리자 쪽이 남긴다
     * @param now        행사 줄을 잠근 뒤의 시각. 이 조치는 모두 이 시각으로 본다
     */
    record Target(Optional<StaffPermissionResult> staff, Event event, EventSchedule schedule, Instant now) {

        long eventId() {
            return schedule.eventId();
        }

        String title() {
            return event.basicInformation().title().value();
        }

        /** @throws RuleViolationException 확인하려고 적은 행사명이 다르면({@link EventChangeErrorCode#EVENT_TITLE_MISMATCH}) */
        void requireTitle(String typed) {
            if (!Normalizer.normalize(typed.strip(), Normalizer.Form.NFC).equals(title())) {
                throw new RuleViolationException(EventChangeErrorCode.EVENT_TITLE_MISMATCH, "행사 " + eventId());
            }
        }

        /** @throws RuleViolationException 정산을 마친 행사면({@link EventChangeErrorCode#EVENT_ALREADY_SETTLED}) */
        void requireNotSettled() {
            if (event.status() == EventStatus.SETTLED) {
                throw new RuleViolationException(EventChangeErrorCode.EVENT_ALREADY_SETTLED, "행사 " + eventId());
            }
        }
    }

    /** 권한을 확인하고 행사 줄까지 잠근다. */
    Target lock(ActingStaff actingStaff, long eventId, StaffAction action) {
        StaffPermissionResult permission = EventEditingLocks.lockOrganizer(checkStaffPermissionUseCase, staffAccountRepository,
                organizerRepository, new CheckStaffPermissionQuery(actingStaff, action));
        Event event = EventEditingLocks.lockEvent(eventRepository, scheduleRepository, permission, eventId, clock);
        return target(Optional.of(permission), event, clock.instant());
    }

    /** 관리자가 주최자 대신 조치할 행사를 잠근다 — 권한은 관리자 쪽이 확인했다. */
    Target lockForAdmin(long eventId) {
        Event event = eventRepository.findByIdForUpdate(eventId).orElseThrow(() -> notFound(eventId));
        Target target = target(Optional.empty(), event, clock.instant());
        if (event.advanceByTime(target.schedule(), target.now())) {
            eventRepository.save(event);
        }
        return target;
    }

    /** 잠그지 않고 읽는다 — 조치하기 전에 보는 화면이 쓴다. 스냅숏 하나(REPEATABLE READ)인 트랜잭션에서 부른다. */
    Target read(ActingStaff actingStaff, long eventId, StaffAction action) {
        StaffPermissionResult permission = checkStaffPermissionUseCase.check(new CheckStaffPermissionQuery(actingStaff, action));
        Event event = eventRepository.findById(eventId).filter(found -> permission.covers(found.organizerId()))
                .orElseThrow(() -> notFound(eventId));
        return target(Optional.of(permission), event, clock.instant());
    }

    /** 관리자가 조치하기 전에 보는 화면이 쓴다. */
    Target readForAdmin(long eventId) {
        return target(Optional.empty(), eventRepository.findById(eventId).orElseThrow(() -> notFound(eventId)), clock.instant());
    }

    private static NotFoundException notFound(long eventId) {
        return new NotFoundException(EventErrorCode.EVENT_NOT_FOUND, "행사 " + eventId);
    }

    /** 판매를 시작하지 않은 행사에는 조치할 것이 없다 — 위저드에서 고치거나 지운다. */
    private Target target(Optional<StaffPermissionResult> staff, Event event, Instant now) {
        long eventId = event.id().orElseThrow();
        if (event.status() == EventStatus.DRAFT) {
            throw new RuleViolationException(EventErrorCode.EVENT_NOT_CANCELLABLE, "행사 " + eventId + " — 작성 중");
        }
        return new Target(staff, event, scheduleRepository.findByEventId(eventId).orElseThrow(), now);
    }

    /** 운영진의 조작 기록에 남긴다. 관리자가 대신 했으면 남기지 않는다. */
    void record(Target target, String summary) {
        target.staff().ifPresent(staff -> recordStaffOperationUseCase.record(new RecordStaffOperationCommand(staff,
                StaffOperationTargetKind.EVENT, target.eventId(), summary, target.now())));
    }
}
