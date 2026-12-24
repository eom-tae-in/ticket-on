package com.ticketon.application.admin.service;

import com.ticketon.application.account.port.out.AdminAccountRepository;
import com.ticketon.application.admin.port.in.ReissueTicketQrCommand;
import com.ticketon.application.admin.port.in.ReissueTicketQrUseCase;
import com.ticketon.application.booking.port.in.GetQrReissueTicketsUseCase;
import com.ticketon.application.booking.port.in.QrReissueTicketsResult;
import com.ticketon.application.notification.port.in.SendNotificationUseCase;
import com.ticketon.application.ticket.port.out.QrReissueRequestRepository;
import com.ticketon.application.ticket.port.out.TicketRepository;
import com.ticketon.common.TokenGenerator;
import com.ticketon.common.WebAddress;
import com.ticketon.domain.account.AdminAccount;
import com.ticketon.domain.account.AdminAction;
import com.ticketon.domain.admin.AdminOperationRecord;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.ticket.PreviousQrKey;
import com.ticketon.domain.ticket.QrKey;
import com.ticketon.domain.ticket.QrReissueRequest;
import com.ticketon.domain.ticket.TicketErrorCode;
import com.ticketon.domain.ticket.TicketParentKind;
import java.time.Clock;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** QR 재발행 — 열쇠 교체, 옛 열쇠 이력, 신청 결과, 조작 기록이 한 트랜잭션이다. 신청 줄, 티켓 줄 순서로 잠근다. */
@Service
public class ReissueTicketQrService implements ReissueTicketQrUseCase {

    private final AdminAccountRepository adminAccountRepository;
    private final QrReissueRequestRepository qrReissueRequestRepository;
    private final TicketRepository ticketRepository;
    private final GetQrReissueTicketsUseCase getQrReissueTicketsUseCase;
    private final AdminOperationRecorder operationRecorder;
    private final SendNotificationUseCase sendNotificationUseCase;
    private final TokenGenerator tokenGenerator;
    private final WebAddress webAddress;
    private final Clock clock;

    ReissueTicketQrService(AdminAccountRepository adminAccountRepository, QrReissueRequestRepository qrReissueRequestRepository,
            TicketRepository ticketRepository, GetQrReissueTicketsUseCase getQrReissueTicketsUseCase,
            AdminOperationRecorder operationRecorder, SendNotificationUseCase sendNotificationUseCase, TokenGenerator tokenGenerator,
            WebAddress webAddress, Clock clock) {
        this.adminAccountRepository = adminAccountRepository;
        this.qrReissueRequestRepository = qrReissueRequestRepository;
        this.ticketRepository = ticketRepository;
        this.getQrReissueTicketsUseCase = getQrReissueTicketsUseCase;
        this.operationRecorder = operationRecorder;
        this.sendNotificationUseCase = sendNotificationUseCase;
        this.tokenGenerator = tokenGenerator;
        this.webAddress = webAddress;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void reissue(ReissueTicketQrCommand command) {
        AdminAccount admin = ReviewingAdmin.of(adminAccountRepository, command.admin());
        admin.requirePermission(AdminAction.REISSUE_TICKET_QR);
        QrReissueRequest request = qrReissueRequestRepository.findByIdForUpdate(command.requestId())
                .orElseThrow(() -> new NotFoundException(TicketErrorCode.QR_REISSUE_REQUEST_NOT_FOUND, "신청 " + command.requestId()));
        Instant now = clock.instant();
        request.reissue(command.ticketIds(), now);
        ticketRepository.findByParentForUpdate(TicketParentKind.BOOKING, request.bookingId()).stream()
                .filter(ticket -> command.ticketIds().contains(ticket.id().orElseThrow()))
                .forEach(ticket -> {
                    PreviousQrKey previous = ticket.reissueKey(QrKey.issue(tokenGenerator.urlSafe(QrKey.LENGTH)), now);
                    ticketRepository.replaceQrKey(ticket, previous);
                });
        qrReissueRequestRepository.update(request);
        QrReissueTicketsResult booking = getQrReissueTicketsUseCase.get(request.bookingId());
        operationRecorder.record(AdminOperationRecord.ticketQrReissued(admin.accountRef(), command.requestId(),
                QrReissueNotice.targetOf(booking), command.ticketIds().size(), now));
        sendNotificationUseCase.send(QrReissueNotice.reissued(request, booking, webAddress));
    }
}
