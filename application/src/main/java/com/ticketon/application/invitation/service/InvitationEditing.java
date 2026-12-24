package com.ticketon.application.invitation.service;

import com.ticketon.application.account.port.out.StaffAccountRepository;
import com.ticketon.application.event.port.out.EventRepository;
import com.ticketon.application.event.port.out.EventScheduleRepository;
import com.ticketon.application.event.port.out.FloorPlanRepository;
import com.ticketon.application.event.service.EventEditingLocks;
import com.ticketon.application.invitation.port.out.InvitationRepository;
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
import com.ticketon.domain.invitation.Invitation;
import com.ticketon.domain.invitation.InvitationErrorCode;
import com.ticketon.domain.organizer.StaffAction;
import com.ticketon.domain.organizer.StaffOperationTargetKind;
import java.time.Clock;
import java.time.Instant;
import org.springframework.stereotype.Component;

/**
 * 초대권을 발권 · 회수 · 다시 보내는 흐름이 함께 쓰는 차례 — 권한 확인과 잠금(계정 → 주최자 → 행사, {@link EventEditingLocks}), 그 행사의 초대권인지,
 * 조작 기록. 행사 줄을 잠그므로 같은 행사의 회차 · 도면 편집과 겹치지 않고, 같은 초대권을 두 사람이 함께 회수해도 차례로 처리된다. 재고 줄은 그 뒤에
 * {@link InvitationStock}이 잠근다. <b>부르는 유스케이스의 트랜잭션 안에서 돈다.</b>
 */
@Component
class InvitationEditing {

    private final CheckStaffPermissionUseCase checkStaffPermissionUseCase;
    private final RecordStaffOperationUseCase recordStaffOperationUseCase;
    private final StaffAccountRepository staffAccountRepository;
    private final OrganizerRepository organizerRepository;
    private final EventRepository eventRepository;
    private final EventScheduleRepository scheduleRepository;
    private final FloorPlanRepository floorPlanRepository;
    private final InvitationRepository invitationRepository;
    private final Clock clock;

    InvitationEditing(CheckStaffPermissionUseCase checkStaffPermissionUseCase, RecordStaffOperationUseCase recordStaffOperationUseCase,
            StaffAccountRepository staffAccountRepository, OrganizerRepository organizerRepository, EventRepository eventRepository,
            EventScheduleRepository scheduleRepository, FloorPlanRepository floorPlanRepository, InvitationRepository invitationRepository,
            Clock clock) {
        this.checkStaffPermissionUseCase = checkStaffPermissionUseCase;
        this.recordStaffOperationUseCase = recordStaffOperationUseCase;
        this.staffAccountRepository = staffAccountRepository;
        this.organizerRepository = organizerRepository;
        this.eventRepository = eventRepository;
        this.scheduleRepository = scheduleRepository;
        this.floorPlanRepository = floorPlanRepository;
        this.invitationRepository = invitationRepository;
        this.clock = clock;
    }

    /** 권한을 확인하고 행사 줄까지 잠근 뒤 행사를 읽는다. */
    Locked lock(ActingStaff actingStaff, long eventId) {
        StaffPermissionResult permission = EventEditingLocks.lockOrganizer(checkStaffPermissionUseCase, staffAccountRepository,
                organizerRepository, new CheckStaffPermissionQuery(actingStaff, StaffAction.MANAGE_INVITATIONS));
        return new Locked(permission, read(EventEditingLocks.lockEvent(eventRepository, scheduleRepository, permission, eventId, clock)));
    }

    /** 잠그지 않고 읽는다 — 화면에 보이는 조회가 쓴다. */
    InvitationEvent readFor(ActingStaff actingStaff, long eventId) {
        return read(requireStaffOf(actingStaff, eventId));
    }

    /** 초대권을 다루는 운영진인지, 그 주최자의 행사인지만 확인한다. */
    Event requireStaffOf(ActingStaff actingStaff, long eventId) {
        StaffPermissionResult permission = checkStaffPermissionUseCase.check(
                new CheckStaffPermissionQuery(actingStaff, StaffAction.MANAGE_INVITATIONS));
        return eventRepository.findById(eventId)
                .filter(event -> permission.covers(event.organizerId()))
                .orElseThrow(() -> new NotFoundException(EventErrorCode.EVENT_NOT_FOUND,
                        "행사 " + eventId + ", 주최자 " + permission.organizerId()));
    }

    /** 회차가 없는 행사는 작성 중이다 — 판매 시작 검증이 회차를 요구한다. */
    private InvitationEvent read(Event event) {
        long eventId = event.id().orElseThrow();
        return new InvitationEvent(event, scheduleRepository.findByEventId(eventId)
                .orElseThrow(() -> new RuleViolationException(InvitationErrorCode.DRAFT_EVENT_NOT_INVITABLE, "행사 " + eventId + " — 일정 없음")),
                floorPlanRepository.findByEventId(eventId));
    }

    /** @throws NotFoundException 없거나 다른 행사의 초대권이면({@link InvitationErrorCode#INVITATION_NOT_FOUND}) */
    Invitation invitation(long eventId, long invitationId) {
        return invitationRepository.findById(invitationId)
                .filter(invitation -> invitation.eventId() == eventId)
                .orElseThrow(() -> new NotFoundException(InvitationErrorCode.INVITATION_NOT_FOUND, "행사 " + eventId + ", 초대권 " + invitationId));
    }

    void record(Locked locked, String summary, Instant now) {
        recordStaffOperationUseCase.record(new RecordStaffOperationCommand(locked.permission(), StaffOperationTargetKind.EVENT,
                locked.target().eventId(), summary, now));
    }

    /**
     * 잠그고 읽은 것.
     *
     * @param permission 잠근 뒤 다시 확인한 권한 — 조작 기록에 남긴다
     * @param target     FOR UPDATE로 잠근 행사와 그 일정 · 도면
     */
    record Locked(StaffPermissionResult permission, InvitationEvent target) {
    }
}
