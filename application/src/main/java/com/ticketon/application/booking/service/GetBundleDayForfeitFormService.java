package com.ticketon.application.booking.service;

import com.ticketon.application.booking.port.in.BundleDayForfeitFormResult;
import com.ticketon.application.booking.port.in.BundleDayForfeitFormResult.Day;
import com.ticketon.application.booking.port.in.GetBundleDayForfeitFormQuery;
import com.ticketon.application.booking.port.in.GetBundleDayForfeitFormUseCase;
import com.ticketon.domain.booking.Booking;
import com.ticketon.domain.booking.BundleDayForfeit;
import com.ticketon.domain.event.PerformerChange;
import com.ticketon.domain.ticket.Ticket;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Service;

/** 묶음권 하루 포기 화면을 채운다. 잠그지 않는다 — 포기할 때 다시 본다. */
@Service
public class GetBundleDayForfeitFormService implements GetBundleDayForfeitFormUseCase {

    private final OwnBookingReader ownBookingReader;
    private final EventForSaleReader eventForSaleReader;
    private final BundleDayForfeits bundleDayForfeits;
    private final EnteredTickets enteredTickets;
    private final Clock clock;

    GetBundleDayForfeitFormService(OwnBookingReader ownBookingReader, EventForSaleReader eventForSaleReader, BundleDayForfeits bundleDayForfeits,
            EnteredTickets enteredTickets, Clock clock) {
        this.ownBookingReader = ownBookingReader;
        this.eventForSaleReader = eventForSaleReader;
        this.bundleDayForfeits = bundleDayForfeits;
        this.enteredTickets = enteredTickets;
        this.clock = clock;
    }

    @Override
    public BundleDayForfeitFormResult get(GetBundleDayForfeitFormQuery query) {
        OwnBookingReader.OwnTicket own = ownBookingReader.readByTicket(query.account(), query.ticketId());
        Ticket ticket = own.ticket();
        Booking booking = own.booking();
        TicketsOnSale texts = new TicketsOnSale(eventForSaleReader.read(booking.eventId()), enteredTickets.sessionsOf(List.of(ticket)));
        BundleDayForfeits.OfEvent forfeits = bundleDayForfeits.of(texts.sale(), texts.enteredSessionIds());
        Instant now = clock.instant();
        List<Day> days = forfeits.openSessionIds(ticket, booking, now).stream()
                .map(sessionId -> dayOf(texts, ticket, sessionId, forfeits.changesOf(ticket, booking, sessionId)))
                .toList();
        return new BundleDayForfeitFormResult(query.ticketId(), BookingNoticeText.eventTitleOf(texts.sale()), texts.sale().bundleNameOf(booking),
                texts.labelOf(ticket), texts.sessionsOf(ticket), ticket.paidAmount().won(), ticket.appliedDiscountKind(),
                ticket.appliedDiscountAmount().won(), days);
    }

    private static Day dayOf(TicketsOnSale texts, Ticket ticket, long sessionId, List<PerformerChange> changes) {
        BundleDayForfeit forfeit = BundleDayForfeit.of(ticket, sessionId);
        return new Day(sessionId, texts.sessionsAt(List.of(sessionId)).getFirst(), changes.stream().map(PerformerChange::description).toList(),
                forfeit.dayPrice().won(), forfeit.dayPriceTotal().won(), forfeit.refundAmount().won(), forfeit.compensation().won());
    }
}
