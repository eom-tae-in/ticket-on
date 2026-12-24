package com.ticketon.application.admin.service;

import com.ticketon.application.account.port.out.AdminAccountRepository;
import com.ticketon.application.admin.port.in.ReceivablePaymentUseCase;
import com.ticketon.application.admin.port.in.ReceivableReviewResult;
import com.ticketon.application.organizer.port.out.OrganizerRepository;
import com.ticketon.application.settlement.port.out.OrganizerReceivableRepository;
import com.ticketon.application.settlement.port.out.SettlementQueryPort;
import com.ticketon.application.settlement.port.out.SettlementRepository;
import com.ticketon.application.settlement.query.ClosedEvent;
import com.ticketon.domain.account.AccountRef;
import com.ticketon.domain.account.AdminAccount;
import com.ticketon.domain.account.AdminAction;
import com.ticketon.domain.admin.AdminOperationRecord;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.settlement.OrganizerReceivable;
import com.ticketon.domain.settlement.SettlementErrorCode;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/** 관리자 — 미수금 납부 확인. 주최자 줄을 잠근 뒤 다시 읽어, 같은 순간의 정산 완료가 이 미수금을 빼는 일과 겹치지 않는다. */
@Service
public class ReceivablePaymentService implements ReceivablePaymentUseCase {

    private final AdminAccountRepository adminAccountRepository;
    private final OrganizerRepository organizerRepository;
    private final OrganizerReceivableRepository receivableRepository;
    private final SettlementRepository settlementRepository;
    private final SettlementQueryPort settlementQueryPort;
    private final AdminOperationRecorder operationRecorder;
    private final Clock clock;

    ReceivablePaymentService(AdminAccountRepository adminAccountRepository, OrganizerRepository organizerRepository,
            OrganizerReceivableRepository receivableRepository, SettlementRepository settlementRepository,
            SettlementQueryPort settlementQueryPort, AdminOperationRecorder operationRecorder, Clock clock) {
        this.adminAccountRepository = adminAccountRepository;
        this.organizerRepository = organizerRepository;
        this.receivableRepository = receivableRepository;
        this.settlementRepository = settlementRepository;
        this.settlementQueryPort = settlementQueryPort;
        this.operationRecorder = operationRecorder;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public ReceivableReviewResult get(AccountRef admin, long receivableId) {
        requireReceivableAdmin(admin);
        OrganizerReceivable receivable = find(receivableId);
        return new ReceivableReviewResult(receivable, settlementQueryPort.findClosed(receivable.eventId()).orElseThrow(),
                settlementRepository.findByEventId(receivable.eventId()).orElseThrow().amounts());
    }

    @Override
    @Transactional
    public void confirm(AccountRef account, long receivableId, LocalDate paidOn) {
        AdminAccount admin = requireReceivableAdmin(account);
        organizerRepository.findByIdForUpdate(find(receivableId).organizerId()).orElseThrow();
        OrganizerReceivable receivable = find(receivableId);
        Instant now = clock.instant();
        receivable.confirmPayment(paidOn, now);
        receivableRepository.saveClosed(receivable);
        ClosedEvent event = settlementQueryPort.findClosed(receivable.eventId()).orElseThrow();
        operationRecorder.record(AdminOperationRecord.receivablePaymentConfirmed(admin.accountRef(), receivableId,
                event.organizerName() + " · " + event.title(), receivable.amount(), paidOn, now));
    }

    private AdminAccount requireReceivableAdmin(AccountRef account) {
        AdminAccount admin = ReviewingAdmin.of(adminAccountRepository, account);
        admin.requirePermission(AdminAction.CONFIRM_RECEIVABLE_PAYMENT);
        return admin;
    }

    private OrganizerReceivable find(long receivableId) {
        return receivableRepository.findById(receivableId)
                .orElseThrow(() -> new NotFoundException(SettlementErrorCode.RECEIVABLE_NOT_FOUND, "미수금 " + receivableId));
    }
}
