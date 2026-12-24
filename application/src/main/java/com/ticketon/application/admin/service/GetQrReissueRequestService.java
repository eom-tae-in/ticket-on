package com.ticketon.application.admin.service;

import com.ticketon.application.account.port.out.AdminAccountRepository;
import com.ticketon.application.admin.port.in.GetQrReissueRequestQuery;
import com.ticketon.application.admin.port.in.GetQrReissueRequestUseCase;
import com.ticketon.application.admin.port.in.QrReissueRequestResult;
import com.ticketon.application.admin.port.in.QrReissueRequestResult.RequestedTicket;
import com.ticketon.application.booking.port.in.GetQrReissueTicketsUseCase;
import com.ticketon.application.booking.port.in.QrReissueTicketsResult;
import com.ticketon.application.ticket.port.out.QrReissueRequestRepository;
import com.ticketon.domain.account.AdminAction;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.organizer.RejectionReason;
import com.ticketon.domain.ticket.QrReissueRequest;
import com.ticketon.domain.ticket.TicketErrorCode;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/** 신청과 티켓을 스냅숏 하나로 읽는다. */
@Service
public class GetQrReissueRequestService implements GetQrReissueRequestUseCase {

    private final AdminAccountRepository adminAccountRepository;
    private final QrReissueRequestRepository qrReissueRequestRepository;
    private final GetQrReissueTicketsUseCase getQrReissueTicketsUseCase;

    GetQrReissueRequestService(AdminAccountRepository adminAccountRepository, QrReissueRequestRepository qrReissueRequestRepository,
            GetQrReissueTicketsUseCase getQrReissueTicketsUseCase) {
        this.adminAccountRepository = adminAccountRepository;
        this.qrReissueRequestRepository = qrReissueRequestRepository;
        this.getQrReissueTicketsUseCase = getQrReissueTicketsUseCase;
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public QrReissueRequestResult get(GetQrReissueRequestQuery query) {
        ReviewingAdmin.of(adminAccountRepository, query.admin()).requirePermission(AdminAction.REISSUE_TICKET_QR);
        QrReissueRequest request = qrReissueRequestRepository.findById(query.requestId())
                .orElseThrow(() -> new NotFoundException(TicketErrorCode.QR_REISSUE_REQUEST_NOT_FOUND, "신청 " + query.requestId()));
        QrReissueTicketsResult booking = getQrReissueTicketsUseCase.get(request.bookingId());
        List<RequestedTicket> tickets = booking.tickets().stream()
                .filter(ticket -> request.ticketIds().contains(ticket.ticketId()))
                .map(ticket -> new RequestedTicket(ticket, request.reissuedTicketIds().contains(ticket.ticketId())))
                .toList();
        return new QrReissueRequestResult(query.requestId(), request.status(), booking.bookingNumber(), booking.eventTitle(),
                request.reason().shown(), request.requestedAt(), tickets, request.reviewedAt().orElse(null),
                request.rejectionReason().map(RejectionReason::text).orElse(null));
    }
}
