package com.ticketon.application.booking.service;

import com.ticketon.application.booking.port.in.HeldTicketResult;
import com.ticketon.application.booking.port.in.SeatHoldResult;
import com.ticketon.domain.booking.HeldTicket;
import com.ticketon.domain.booking.SeatHold;
import com.ticketon.domain.booking.SeatHoldTimerStage;
import com.ticketon.domain.booking.TicketReplacement;
import com.ticketon.domain.event.Event;
import java.time.Instant;

/** 선점 → 결과. */
final class SeatHoldResults {

    private SeatHoldResults() {
    }

    static SeatHoldResult of(SeatHold hold, Event event, Instant now) {
        return new SeatHoldResult(hold.id().orElseThrow(), hold.sessionIds(),
                hold.bundleProductId().isPresent() ? hold.bundleProductId().getAsLong() : null,
                hold.timer().stage() == SeatHoldTimerStage.PAYMENT, hold.timeLeftAt(now).toSeconds(),
                hold.maxTickets(event.bookingSettings().seatsPerSelection()), hold.tickets().stream().map(SeatHoldResults::ticket).toList(),
                hold.totalPrice().won(), hold.awaitsRegularPriceConfirmation(),
                hold.replacement().map(TicketReplacement::bookingId).orElse(null));
    }

    private static HeldTicketResult ticket(HeldTicket ticket) {
        return new HeldTicketResult(ticket.zoneId(), ticket.seatId().isPresent() ? ticket.seatId().getAsLong() : null,
                ticket.basePrice().won(), ticket.price().won(), ticket.awaitsRegularPriceConfirmation());
    }
}
