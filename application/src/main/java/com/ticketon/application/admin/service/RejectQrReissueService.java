package com.ticketon.application.admin.service;

import com.ticketon.application.account.port.out.AdminAccountRepository;
import com.ticketon.application.admin.port.in.RejectQrReissueCommand;
import com.ticketon.application.admin.port.in.RejectQrReissueUseCase;
import com.ticketon.application.booking.port.in.GetQrReissueTicketsUseCase;
import com.ticketon.application.booking.port.in.QrReissueTicketsResult;
import com.ticketon.application.notification.port.in.SendNotificationUseCase;
import com.ticketon.application.ticket.port.out.QrReissueRequestRepository;
import com.ticketon.domain.account.AdminAccount;
import com.ticketon.domain.account.AdminAction;
import com.ticketon.domain.admin.AdminOperationRecord;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.ticket.QrReissueRequest;
import com.ticketon.domain.ticket.TicketErrorCode;
import java.time.Clock;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** QR 재발행 반려 — 신청 결과와 조작 기록이 한 트랜잭션이다. */
@Service
public class RejectQrReissueService implements RejectQrReissueUseCase {

    private final AdminAccountRepository adminAccountRepository;
    private final QrReissueRequestRepository qrReissueRequestRepository;
    private final GetQrReissueTicketsUseCase getQrReissueTicketsUseCase;
    private final AdminOperationRecorder operationRecorder;
    private final SendNotificationUseCase sendNotificationUseCase;
    private final Clock clock;

    RejectQrReissueService(AdminAccountRepository adminAccountRepository, QrReissueRequestRepository qrReissueRequestRepository,
            GetQrReissueTicketsUseCase getQrReissueTicketsUseCase, AdminOperationRecorder operationRecorder,
            SendNotificationUseCase sendNotificationUseCase, Clock clock) {
        this.adminAccountRepository = adminAccountRepository;
        this.qrReissueRequestRepository = qrReissueRequestRepository;
        this.getQrReissueTicketsUseCase = getQrReissueTicketsUseCase;
        this.operationRecorder = operationRecorder;
        this.sendNotificationUseCase = sendNotificationUseCase;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void reject(RejectQrReissueCommand command) {
        AdminAccount admin = ReviewingAdmin.of(adminAccountRepository, command.admin());
        admin.requirePermission(AdminAction.REISSUE_TICKET_QR);
        QrReissueRequest request = qrReissueRequestRepository.findByIdForUpdate(command.requestId())
                .orElseThrow(() -> new NotFoundException(TicketErrorCode.QR_REISSUE_REQUEST_NOT_FOUND, "신청 " + command.requestId()));
        Instant now = clock.instant();
        request.reject(command.reason(), now);
        qrReissueRequestRepository.update(request);
        QrReissueTicketsResult booking = getQrReissueTicketsUseCase.get(request.bookingId());
        operationRecorder.record(AdminOperationRecord.qrReissueRejected(admin.accountRef(), command.requestId(),
                QrReissueNotice.targetOf(booking), command.reason(), now));
        sendNotificationUseCase.send(QrReissueNotice.rejected(request, booking, command.reason()));
    }
}
