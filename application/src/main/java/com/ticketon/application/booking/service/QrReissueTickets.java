package com.ticketon.application.booking.service;

import com.ticketon.application.booking.port.in.QrReissueTicketsResult;
import com.ticketon.application.booking.port.in.QrReissueTicketsResult.ReissuableTicket;
import com.ticketon.application.ticket.port.out.QrReissueRequestRepository;
import com.ticketon.application.ticket.port.out.TicketRepository;
import com.ticketon.domain.booking.Booking;
import com.ticketon.domain.ticket.TicketParentKind;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Component;

/** 한 예매 건의 티켓을 재발행 화면에 보일 말로 바꾼다 — 관객의 신청 화면과 관리자의 처리 화면이 함께 쓴다. */
@Component
class QrReissueTickets {

    private final EventForSaleReader eventForSaleReader;
    private final TicketRepository ticketRepository;
    private final QrReissueRequestRepository qrReissueRequestRepository;
    private final Clock clock;

    QrReissueTickets(EventForSaleReader eventForSaleReader, TicketRepository ticketRepository,
            QrReissueRequestRepository qrReissueRequestRepository, Clock clock) {
        this.eventForSaleReader = eventForSaleReader;
        this.ticketRepository = ticketRepository;
        this.qrReissueRequestRepository = qrReissueRequestRepository;
        this.clock = clock;
    }

    QrReissueTicketsResult of(Booking booking) {
        long bookingId = booking.id().orElseThrow();
        Instant now = clock.instant();
        TicketsOnSale texts = new TicketsOnSale(eventForSaleReader.read(booking.eventId()));
        Set<Long> requested = qrReissueRequestRepository.findRequestedTicketIds(bookingId);
        List<ReissuableTicket> tickets = ticketRepository.findByParent(TicketParentKind.BOOKING, bookingId).stream()
                .map(ticket -> new ReissuableTicket(ticket.id().orElseThrow(), texts.labelOf(ticket), texts.sessionsOf(ticket),
                        ticket.isCancelled(), texts.hasEnded(ticket, now), requested.contains(ticket.id().orElseThrow())))
                .toList();
        return new QrReissueTicketsResult(bookingId, booking.number().shown(), BookingNoticeText.eventTitleOf(texts.sale()), tickets);
    }
}
