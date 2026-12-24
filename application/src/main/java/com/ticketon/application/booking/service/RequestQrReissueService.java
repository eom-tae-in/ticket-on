package com.ticketon.application.booking.service;

import com.ticketon.application.booking.port.in.QrReissueTicketsResult.ReissuableTicket;
import com.ticketon.application.booking.port.in.RequestQrReissueCommand;
import com.ticketon.application.booking.port.in.RequestQrReissueUseCase;
import com.ticketon.application.ticket.port.out.QrReissueRequestRepository;
import com.ticketon.application.ticket.port.out.TicketRepository;
import com.ticketon.domain.booking.Booking;
import com.ticketon.domain.error.ConflictException;
import com.ticketon.domain.ticket.QrReissueRequest;
import com.ticketon.domain.ticket.TicketErrorCode;
import com.ticketon.domain.ticket.TicketParentKind;
import java.time.Clock;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** QR 재발행 신청 — 예매 건의 티켓 줄을 잠그고 본다. 같은 티켓을 두 번 눌러도 신청은 하나다. */
@Service
public class RequestQrReissueService implements RequestQrReissueUseCase {

    private final OwnBookingReader ownBookingReader;
    private final TicketRepository ticketRepository;
    private final QrReissueRequestRepository qrReissueRequestRepository;
    private final QrReissueTickets qrReissueTickets;
    private final Clock clock;

    RequestQrReissueService(OwnBookingReader ownBookingReader, TicketRepository ticketRepository,
            QrReissueRequestRepository qrReissueRequestRepository, QrReissueTickets qrReissueTickets, Clock clock) {
        this.ownBookingReader = ownBookingReader;
        this.ticketRepository = ticketRepository;
        this.qrReissueRequestRepository = qrReissueRequestRepository;
        this.qrReissueTickets = qrReissueTickets;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void request(RequestQrReissueCommand command) {
        Booking booking = ownBookingReader.readPaid(command.account(), command.bookingId());
        ticketRepository.findByParentForUpdate(TicketParentKind.BOOKING, command.bookingId());
        List<ReissuableTicket> tickets = qrReissueTickets.of(booking).tickets();
        command.ticketIds().forEach(ticketId -> requireReissuable(tickets, ticketId));
        qrReissueRequestRepository.add(QrReissueRequest.submit(booking.eventId(), command.bookingId(), command.account().id(),
                command.ticketIds(), command.reason(), clock.instant()));
    }

    private static void requireReissuable(List<ReissuableTicket> tickets, long ticketId) {
        ReissuableTicket ticket = tickets.stream().filter(candidate -> candidate.ticketId() == ticketId).findFirst()
                .orElseThrow(() -> refused(TicketErrorCode.QR_REISSUE_CHOICE_OUTDATED, ticketId));
        if (ticket.cancelled()) {
            throw refused(TicketErrorCode.TICKET_QR_CANCELLED, ticketId);
        }
        if (ticket.ended()) {
            throw refused(TicketErrorCode.TICKET_QR_ENDED, ticketId);
        }
        if (ticket.requested()) {
            throw refused(TicketErrorCode.QR_REISSUE_ALREADY_REQUESTED, ticketId);
        }
    }

    private static ConflictException refused(TicketErrorCode reason, long ticketId) {
        return new ConflictException(reason, "티켓 " + ticketId);
    }
}
