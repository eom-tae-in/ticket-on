package com.ticketon.application.admin.service;

import com.ticketon.application.account.port.out.AdminAccountRepository;
import com.ticketon.application.account.port.out.StaffAccountRepository;
import com.ticketon.application.admin.port.in.GetChangeToConfirmUseCase;
import com.ticketon.application.organizer.port.out.OrganizerNameChangeRepository;
import com.ticketon.application.organizer.port.out.OrganizerRepository;
import com.ticketon.application.organizer.port.out.OwnershipChangeRepository;
import com.ticketon.domain.account.AccountRef;
import com.ticketon.domain.account.AdminAction;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.organizer.OrganizerErrorCode;
import com.ticketon.domain.organizer.OrganizerNameChange;
import com.ticketon.domain.organizer.OrganizerNameChangeEntry;
import com.ticketon.domain.organizer.OwnershipChange;
import com.ticketon.domain.organizer.OwnershipTransfer;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class GetChangeToConfirmService implements GetChangeToConfirmUseCase {

    private final AdminAccountRepository adminAccountRepository;
    private final OrganizerNameChangeRepository nameChangeRepository;
    private final OwnershipChangeRepository ownershipChangeRepository;
    private final OrganizerRepository organizerRepository;
    private final StaffAccountRepository staffAccountRepository;

    GetChangeToConfirmService(AdminAccountRepository adminAccountRepository, OrganizerNameChangeRepository nameChangeRepository,
            OwnershipChangeRepository ownershipChangeRepository, OrganizerRepository organizerRepository,
            StaffAccountRepository staffAccountRepository) {
        this.adminAccountRepository = adminAccountRepository;
        this.nameChangeRepository = nameChangeRepository;
        this.ownershipChangeRepository = ownershipChangeRepository;
        this.organizerRepository = organizerRepository;
        this.staffAccountRepository = staffAccountRepository;
    }

    @Override
    public ChangeToConfirm getNameChange(AccountRef admin, long organizerNameChangeId) {
        ReviewingAdmin.of(adminAccountRepository, admin).requirePermission(AdminAction.CONFIRM_ORGANIZER_NAME_CHANGE);
        OrganizerNameChangeEntry entry = nameChangeRepository.findById(organizerNameChangeId)
                .orElseThrow(() -> new NotFoundException(OrganizerErrorCode.ORGANIZER_NAME_CHANGE_NOT_FOUND,
                        "주최자명 변경 " + organizerNameChangeId));
        OrganizerNameChange change = entry.change();
        return new ChangeToConfirm(entry.organizerId(), nameOf(entry.organizerId()), change.previousName().value(), change.newName().value(),
                nicknameOf(change.changedByStaffAccountId()), change.changedAt(), entry.confirmedAt().orElse(null));
    }

    @Override
    public ChangeToConfirm getOwnershipChange(AccountRef admin, long ownershipChangeId) {
        ReviewingAdmin.of(adminAccountRepository, admin).requirePermission(AdminAction.CONFIRM_OWNERSHIP_CHANGE);
        OwnershipChange change = ownershipChangeRepository.findById(ownershipChangeId)
                .orElseThrow(() -> new NotFoundException(OrganizerErrorCode.OWNERSHIP_CHANGE_NOT_FOUND, "소유자 변경 " + ownershipChangeId));
        OwnershipTransfer transfer = change.transfer();
        String previousOwner = nicknameOf(transfer.previousOwnerStaffAccountId());
        return new ChangeToConfirm(transfer.organizerId(), nameOf(transfer.organizerId()), previousOwner, nicknameOf(transfer.newOwnerStaffAccountId()),
                previousOwner, transfer.transferredAt(), change.confirmedAt().orElse(null));
    }

    private String nameOf(long organizerId) {
        return organizerRepository.findById(organizerId).orElseThrow().name().value();
    }

    private String nicknameOf(long staffAccountId) {
        return staffAccountRepository.findById(staffAccountId).orElseThrow().nickname().value();
    }
}
