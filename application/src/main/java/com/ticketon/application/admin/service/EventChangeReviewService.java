package com.ticketon.application.admin.service;

import com.ticketon.application.account.port.out.AdminAccountRepository;
import com.ticketon.application.admin.port.in.ReviewEventChangeUseCase;
import com.ticketon.application.eventchange.port.in.DecideEventChangeUseCase;
import com.ticketon.application.eventchange.port.in.DecidedEventChangeResult;
import com.ticketon.application.eventchange.port.in.EventChangeReviewResult;
import com.ticketon.domain.account.AccountRef;
import com.ticketon.domain.account.AdminAccount;
import com.ticketon.domain.account.AdminAction;
import com.ticketon.domain.admin.AdminOperationRecord;
import com.ticketon.domain.organizer.RejectionReason;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/** 연기 · 장소 변경 승인 — 바꾸고 알리는 일은 {@link DecideEventChangeUseCase}가 하고, 여기서는 권한과 조작 기록을 맡는다. */
@Service
public class EventChangeReviewService implements ReviewEventChangeUseCase {

    private final AdminAccountRepository adminAccountRepository;
    private final DecideEventChangeUseCase decideEventChangeUseCase;
    private final AdminOperationRecorder operationRecorder;

    EventChangeReviewService(AdminAccountRepository adminAccountRepository, DecideEventChangeUseCase decideEventChangeUseCase,
            AdminOperationRecorder operationRecorder) {
        this.adminAccountRepository = adminAccountRepository;
        this.decideEventChangeUseCase = decideEventChangeUseCase;
        this.operationRecorder = operationRecorder;
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public EventChangeReviewResult get(AccountRef admin, long requestId) {
        permitted(admin);
        return decideEventChangeUseCase.review(requestId);
    }

    @Override
    @Transactional
    public void approve(AccountRef admin, long requestId) {
        AdminAccount reviewer = permitted(admin);
        DecidedEventChangeResult decided = decideEventChangeUseCase.approve(requestId);
        operationRecorder.record(AdminOperationRecord.eventChangeApproved(reviewer.accountRef(), requestId, decided.target(), decided.decidedAt()));
    }

    @Override
    @Transactional
    public void reject(AccountRef admin, long requestId, RejectionReason reason) {
        AdminAccount reviewer = permitted(admin);
        DecidedEventChangeResult decided = decideEventChangeUseCase.reject(requestId, reason);
        operationRecorder.record(AdminOperationRecord.eventChangeRejected(reviewer.accountRef(), requestId, decided.target(), reason,
                decided.decidedAt()));
    }

    private AdminAccount permitted(AccountRef admin) {
        AdminAccount reviewer = ReviewingAdmin.of(adminAccountRepository, admin);
        reviewer.requirePermission(AdminAction.DECIDE_EVENT_CHANGE_REQUEST);
        return reviewer;
    }
}
