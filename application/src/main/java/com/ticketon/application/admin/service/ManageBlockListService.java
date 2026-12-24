package com.ticketon.application.admin.service;

import com.ticketon.application.account.port.out.AdminAccountRepository;
import com.ticketon.application.admin.port.in.BlockListResult;
import com.ticketon.application.admin.port.in.BlockListResult.Staff;
import com.ticketon.application.admin.port.in.ManageBlockListUseCase;
import com.ticketon.application.admin.port.out.BlockListQueryPort;
import com.ticketon.application.organizer.port.out.OrganizerRepository;
import com.ticketon.application.organizer.port.out.StaffBlockRepository;
import com.ticketon.domain.account.AccountRef;
import com.ticketon.domain.account.AdminAccount;
import com.ticketon.domain.account.AdminAction;
import com.ticketon.domain.admin.AdminOperationRecord;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.organizer.OrganizerErrorCode;
import com.ticketon.domain.organizer.StaffBlock;
import java.time.Clock;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 차단 목록. 거는 일은 영구 정지가 한다({@link SuspendOrganizerService}). 그래서 푸는 일도 최고 관리자만 한다. */
@Service
public class ManageBlockListService implements ManageBlockListUseCase {

    private final AdminAccountRepository adminAccountRepository;
    private final BlockListQueryPort blockListQueryPort;
    private final StaffBlockRepository staffBlockRepository;
    private final OrganizerRepository organizerRepository;
    private final AdminOperationRecorder operationRecorder;
    private final Clock clock;

    ManageBlockListService(AdminAccountRepository adminAccountRepository, BlockListQueryPort blockListQueryPort,
            StaffBlockRepository staffBlockRepository, OrganizerRepository organizerRepository, AdminOperationRecorder operationRecorder,
            Clock clock) {
        this.adminAccountRepository = adminAccountRepository;
        this.blockListQueryPort = blockListQueryPort;
        this.staffBlockRepository = staffBlockRepository;
        this.organizerRepository = organizerRepository;
        this.operationRecorder = operationRecorder;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public BlockListResult get(AccountRef admin) {
        permitted(admin, AdminAction.REVIEW_ORGANIZER_APPLICATION);
        return new BlockListResult(blockListQueryPort.findPermanentlySuspendedOrganizers(), staffBlockRepository.findActive().stream()
                .map(block -> new Staff(block, organizerRepository.findById(block.organizerId()).orElseThrow().name().value())).toList(),
                blockListQueryPort.findBlockedPhoneNumbers());
    }

    @Override
    @Transactional
    public void liftStaffBlock(AccountRef admin, long blockId) {
        AccountRef permitted = permitted(admin, AdminAction.PERMANENTLY_SUSPEND_ORGANIZER);
        StaffBlock block = staffBlockRepository.findActiveByIdForUpdate(blockId)
                .orElseThrow(() -> new NotFoundException(OrganizerErrorCode.STAFF_BLOCK_NOT_FOUND, "차단 " + blockId));
        Instant now = clock.instant();
        block.lift(now);
        staffBlockRepository.saveLift(block);
        operationRecorder.record(AdminOperationRecord.staffBlockLifted(permitted, block, now));
    }

    private AccountRef permitted(AccountRef admin, AdminAction action) {
        AdminAccount account = ReviewingAdmin.of(adminAccountRepository, admin);
        account.requirePermission(action);
        return account.accountRef();
    }
}
