package com.ticketon.application.organizer.service;

import com.ticketon.application.organizer.port.in.CancelStaffInvitationCommand;
import com.ticketon.application.organizer.port.in.CancelStaffInvitationUseCase;
import com.ticketon.application.organizer.port.in.CheckStaffPermissionQuery;
import com.ticketon.application.organizer.port.in.CheckStaffPermissionUseCase;
import com.ticketon.application.organizer.port.in.RecordStaffOperationCommand;
import com.ticketon.application.organizer.port.in.RecordStaffOperationUseCase;
import com.ticketon.application.organizer.port.in.StaffPermissionResult;
import com.ticketon.application.organizer.port.out.OrganizerStaffRepository;
import com.ticketon.application.organizer.port.out.StaffInvitationRepository;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.organizer.OrganizerErrorCode;
import com.ticketon.domain.organizer.StaffAction;
import com.ticketon.domain.organizer.StaffInvitation;
import com.ticketon.domain.organizer.StaffOperationTargetKind;
import java.time.Clock;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 운영자 초대 취소 — 취소 규칙은 {@link StaffInvitation#cancel}이 보고, 여기서는 권한을 확인하고 초대를 잠그고 읽어 넘긴 뒤 저장하고 조작
 * 기록을 남긴다. 받은 사람에게 메일은 보내지 않는다 — 받은 초대에서 사라진다.
 */
@Service
public class CancelStaffInvitationService implements CancelStaffInvitationUseCase {

    private final CheckStaffPermissionUseCase checkStaffPermissionUseCase;
    private final RecordStaffOperationUseCase recordStaffOperationUseCase;
    private final OrganizerStaffRepository staffRepository;
    private final StaffInvitationRepository invitationRepository;
    private final Clock clock;

    public CancelStaffInvitationService(CheckStaffPermissionUseCase checkStaffPermissionUseCase,
            RecordStaffOperationUseCase recordStaffOperationUseCase, OrganizerStaffRepository staffRepository,
            StaffInvitationRepository invitationRepository, Clock clock) {
        this.checkStaffPermissionUseCase = checkStaffPermissionUseCase;
        this.recordStaffOperationUseCase = recordStaffOperationUseCase;
        this.staffRepository = staffRepository;
        this.invitationRepository = invitationRepository;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void cancel(CancelStaffInvitationCommand command) {
        Instant now = clock.instant();
        StaffPermissionResult permission = checkStaffPermissionUseCase.check(
                new CheckStaffPermissionQuery(command.actingStaff(), StaffAction.INVITE_STAFF));
        long organizerId = permission.organizerId();
        StaffInvitation invitation = invitationRepository.findByIdForUpdate(command.invitationId())
                .filter(found -> found.organizerId() == organizerId)
                .orElseThrow(() -> new NotFoundException(OrganizerErrorCode.STAFF_INVITATION_NOT_FOUND,
                        "주최자 " + organizerId + ", 초대 " + command.invitationId()));

        invitation.cancel(staffRepository.findByOrganizerId(organizerId), permission.staffAccountId(), now);

        invitationRepository.saveCancellation(invitation);
        recordStaffOperationUseCase.record(new RecordStaffOperationCommand(permission,
                StaffOperationTargetKind.STAFF_INVITATION, command.invitationId(),
                "운영자 초대 취소 · " + invitation.inviteeEmail().value(), now));
    }
}
