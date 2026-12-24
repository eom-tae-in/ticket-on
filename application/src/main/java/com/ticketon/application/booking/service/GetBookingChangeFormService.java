package com.ticketon.application.booking.service;

import com.ticketon.application.booking.port.in.BookingChangeFormResult;
import com.ticketon.application.booking.port.in.BookingChangeFormResult.ChangeableTicket;
import com.ticketon.application.booking.port.in.GetBookingChangeFormUseCase;
import com.ticketon.application.booking.port.in.OwnBookingQuery;
import com.ticketon.application.booking.port.in.PublicEventResult;
import com.ticketon.application.ticket.port.out.TicketRepository;
import com.ticketon.domain.booking.Booking;
import com.ticketon.domain.booking.BookingErrorCode;
import com.ticketon.domain.event.EventStatus;
import com.ticketon.domain.event.SessionStatus;
import com.ticketon.domain.ticket.Ticket;
import com.ticketon.domain.ticket.TicketParentKind;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/** 바꿀 티켓과 옮길 회차를 스냅숏 하나로 읽는다. */
@Service
public class GetBookingChangeFormService implements GetBookingChangeFormUseCase {

    private final OwnBookingReader ownBookingReader;
    private final EventForSaleReader eventForSaleReader;
    private final EventOfferReader eventOfferReader;
    private final TicketRepository ticketRepository;
    private final ChangingTickets changingTickets;
    private final EnteredTickets enteredTickets;
    private final Clock clock;

    GetBookingChangeFormService(OwnBookingReader ownBookingReader, EventForSaleReader eventForSaleReader, EventOfferReader eventOfferReader,
            TicketRepository ticketRepository, ChangingTickets changingTickets, EnteredTickets enteredTickets,
            Clock clock) {
        this.ownBookingReader = ownBookingReader;
        this.eventForSaleReader = eventForSaleReader;
        this.eventOfferReader = eventOfferReader;
        this.ticketRepository = ticketRepository;
        this.changingTickets = changingTickets;
        this.enteredTickets = enteredTickets;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public BookingChangeFormResult get(OwnBookingQuery query) {
        Instant now = clock.instant();
        Booking booking = ownBookingReader.readPaid(query.account(), query.bookingId());
        TicketsOnSale texts = new TicketsOnSale(eventForSaleReader.read(booking.eventId()));
        TicketPayments payments = changingTickets.paymentsOf(booking);
        List<Ticket> valid = ticketRepository.findByParent(TicketParentKind.BOOKING, query.bookingId()).stream()
                .filter(ticket -> !ticket.isCancelled())
                .toList();
        Set<Long> entered = enteredTickets.idsAmong(valid);
        List<ChangeableTicket> tickets = valid.stream()
                .map(ticket -> ticketOf(texts, payments, ticket, entered.contains(ticket.id().orElseThrow()), now))
                .toList();
        return new BookingChangeFormResult(query.bookingId(), booking.number().shown(), BookingNoticeText.eventTitleOf(texts.sale()),
                texts.sale().event().publicAddress().value(), tickets, bookableSessions(texts.sale(), now));
    }

    private static ChangeableTicket ticketOf(TicketsOnSale texts, TicketPayments payments, Ticket ticket, boolean entered,
            Instant now) {
        Optional<BookingErrorCode> refusal = ChangingTickets.calculatorOf(texts.sale()).refusalOf(ticket, entered, now);
        return new ChangeableTicket(ticket.id().orElseThrow(), texts.labelOf(ticket), texts.sessionsOf(ticket), refusal.isPresent() ? null
                : TicketRefundLines.of(ticket, ChangingTickets.calculatorOf(texts.sale())
                        .refundOf(ticket, payments.paymentOf(ticket).paidAt().orElseThrow(), now)),
                refusal.map(BookingErrorCode::message).orElse(null));
    }

    private List<PublicEventResult.Session> bookableSessions(EventForSale sale, Instant now) {
        EventOffer offer = eventOfferReader.read(sale.event(), now);
        if (offer.status() != EventStatus.ON_SALE) {
            return List.of();
        }
        return offer.sessions().stream().filter(session -> !session.cancelled() && session.status() == SessionStatus.ON_SALE).toList();
    }
}
