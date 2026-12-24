package com.ticketon.application.booking.service;

import com.ticketon.application.booking.port.in.GetPaymentHistoryUseCase;
import com.ticketon.application.booking.port.in.OwnBookingQuery;
import com.ticketon.application.booking.port.in.PaymentHistoryResult;
import com.ticketon.application.payment.port.out.PaymentHistoryRepository;
import com.ticketon.application.ticket.port.out.TicketRepository;
import com.ticketon.domain.booking.Booking;
import com.ticketon.domain.payment.PaymentHistory;
import com.ticketon.domain.payment.PaymentHistoryDescriptionSource;
import com.ticketon.domain.payment.PaymentHistoryTicketLabel;
import com.ticketon.domain.pricing.DiscountKind;
import com.ticketon.domain.ticket.Ticket;
import com.ticketon.domain.ticket.TicketParentKind;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;

/** 결제 · 환불 내역을 읽는다. 줄에는 티켓 id만 있어 표기는 지금 행사를 따라가 만든다. */
@Service
public class GetPaymentHistoryService implements GetPaymentHistoryUseCase {

    private final OwnBookingReader ownBookingReader;
    private final TicketRepository ticketRepository;
    private final PaymentHistoryRepository paymentHistoryRepository;
    private final EventForSaleReader eventForSaleReader;

    GetPaymentHistoryService(OwnBookingReader ownBookingReader, TicketRepository ticketRepository,
            PaymentHistoryRepository paymentHistoryRepository, EventForSaleReader eventForSaleReader) {
        this.ownBookingReader = ownBookingReader;
        this.ticketRepository = ticketRepository;
        this.paymentHistoryRepository = paymentHistoryRepository;
        this.eventForSaleReader = eventForSaleReader;
    }

    @Override
    public PaymentHistoryResult get(OwnBookingQuery query) {
        Booking booking = ownBookingReader.readPaid(query.account(), query.bookingId());
        PaymentHistory history = paymentHistoryRepository.findByBooking(query.bookingId()).orElseThrow();
        List<Ticket> tickets = ticketRepository.findByParent(TicketParentKind.BOOKING, query.bookingId());
        TicketsOnSale texts = new TicketsOnSale(eventForSaleReader.read(booking.eventId()));
        PaymentHistoryDescriptionSource source = sourceOf(texts, tickets);
        Map<Long, String> labels = new HashMap<>();
        tickets.forEach(ticket -> labels.put(ticket.id().orElseThrow(), texts.labelOf(ticket)));
        List<PaymentHistoryResult.Entry> entries = history.entries().stream()
                .map(entry -> new PaymentHistoryResult.Entry(entry.kind(), entry.kind().label(), entry.description(source), entry.amount().won(),
                        !entry.kind().isPayment(), entry.occurredAt(), entry.ticketIds().stream().map(labels::get).toList()))
                .toList();
        return new PaymentHistoryResult(booking.number().shown(), BookingNoticeText.eventTitleOf(texts.sale()), entries,
                history.appliedDiscountSummary(source), history.netPaidAmount().won());
    }

    private static PaymentHistoryDescriptionSource sourceOf(TicketsOnSale texts, List<Ticket> tickets) {
        Map<Long, PaymentHistoryTicketLabel> labels = new HashMap<>();
        Map<Long, DiscountKind> discounts = new HashMap<>();
        Map<Long, List<Long>> sessions = new HashMap<>();
        Map<Long, LocalDate> dates = new HashMap<>();
        Map<Long, LocalTime> startTimes = new HashMap<>();
        for (Ticket ticket : tickets) {
            long ticketId = ticket.id().orElseThrow();
            labels.put(ticketId, texts.seatLabelOf(ticket).map(PaymentHistoryTicketLabel::ofSeat).orElseGet(() ->
                    PaymentHistoryTicketLabel.ofQuantityTicket(ticket.label(texts.zoneNameOf(ticket), texts.seatLabelOf(ticket)))));
            discounts.put(ticketId, ticket.appliedDiscountKind());
            sessions.put(ticketId, ticket.sessionIds());
            for (long sessionId : ticket.sessionIds()) {
                dates.put(sessionId, texts.dateOf(sessionId));
                texts.startTimeOf(sessionId).ifPresent(time -> startTimes.put(sessionId, time));
            }
        }
        return new PaymentHistoryDescriptionSource(labels, discounts, sessions, dates, startTimes);
    }
}
