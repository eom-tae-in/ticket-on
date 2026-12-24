package com.ticketon.application.admin.service;

import com.ticketon.application.account.port.out.AdminAccountRepository;
import com.ticketon.application.admin.port.in.DecideForceMajeureCommand;
import com.ticketon.application.admin.port.in.DecideForceMajeureUseCase;
import com.ticketon.application.admin.port.in.GetForceMajeureReviewQuery;
import com.ticketon.application.admin.port.in.GetForceMajeureReviewUseCase;
import com.ticketon.application.admin.port.out.ForceMajeureReviewQueryPort;
import com.ticketon.application.admin.query.ForceMajeureReview;
import com.ticketon.application.eventchange.port.in.DecideHeldCompensationCommand;
import com.ticketon.application.eventchange.port.in.DecideHeldCompensationUseCase;
import com.ticketon.application.eventchange.port.in.HeldCompensationDecisionResult;
import com.ticketon.domain.account.AdminAccount;
import com.ticketon.domain.account.AdminAction;
import com.ticketon.domain.admin.AdminOperationRecord;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.eventchange.EventChangeErrorCode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/** 불가항력 확인 — 배상을 정하고 내역에 남기는 일은 {@link DecideHeldCompensationUseCase}가 하고, 여기서는 권한과 조작 기록을 맡는다. */
@Service
public class ForceMajeureReviewService implements GetForceMajeureReviewUseCase, DecideForceMajeureUseCase {

    private final AdminAccountRepository adminAccountRepository;
    private final ForceMajeureReviewQueryPort forceMajeureReviewQueryPort;
    private final DecideHeldCompensationUseCase decideHeldCompensationUseCase;
    private final AdminOperationRecorder operationRecorder;

    ForceMajeureReviewService(AdminAccountRepository adminAccountRepository, ForceMajeureReviewQueryPort forceMajeureReviewQueryPort,
            DecideHeldCompensationUseCase decideHeldCompensationUseCase, AdminOperationRecorder operationRecorder) {
        this.adminAccountRepository = adminAccountRepository;
        this.forceMajeureReviewQueryPort = forceMajeureReviewQueryPort;
        this.decideHeldCompensationUseCase = decideHeldCompensationUseCase;
        this.operationRecorder = operationRecorder;
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public ForceMajeureReview get(GetForceMajeureReviewQuery query) {
        ReviewingAdmin.of(adminAccountRepository, query.admin()).requirePermission(AdminAction.CONFIRM_FORCE_MAJEURE);
        return forceMajeureReviewQueryPort.find(query.cancellationId())
                .orElseThrow(() -> new NotFoundException(EventChangeErrorCode.CANCELLATION_NOT_FOUND, "취소 " + query.cancellationId()));
    }

    @Override
    @Transactional
    public void decide(DecideForceMajeureCommand command) {
        AdminAccount admin = ReviewingAdmin.of(adminAccountRepository, command.admin());
        admin.requirePermission(AdminAction.CONFIRM_FORCE_MAJEURE);
        boolean pays = !command.forceMajeure();
        HeldCompensationDecisionResult decided = decideHeldCompensationUseCase.decide(
                new DecideHeldCompensationCommand(command.cancellationId(), pays));
        operationRecorder.record(AdminOperationRecord.heldCompensationDecided(admin.accountRef(), command.cancellationId(), decided.target(), pays,
                decided.amount(), decided.decidedAt()));
    }
}
