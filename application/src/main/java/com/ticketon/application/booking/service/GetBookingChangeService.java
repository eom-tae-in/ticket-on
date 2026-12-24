package com.ticketon.application.booking.service;

import com.ticketon.application.booking.port.in.BookingChangeResult;
import com.ticketon.application.booking.port.in.BookingChangeResult.ChangedTicketResult;
import com.ticketon.application.booking.port.in.BookingFormResult.ConsentResult;
import com.ticketon.application.booking.port.in.GetBookingChangeUseCase;
import com.ticketon.application.booking.port.in.GetSeatHoldQuery;
import com.ticketon.domain.booking.BookingChange;
import com.ticketon.domain.booking.HeldTicket;
import com.ticketon.domain.booking.SeatHold;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.stream.IntStream;
import org.springframework.stereotype.Service;

/** 변경 확정 화면을 읽는다. 잠그지 않는다 — 결제를 요청할 때 다시 계산한다({@link ChangeRequestWriter}). */
@Service
public class GetBookingChangeService implements GetBookingChangeUseCase {

    private final OwnSeatHoldReader ownSeatHoldReader;
    private final EventForSaleReader eventForSaleReader;
    private final ChangingTickets changingTickets;
    private final Clock clock;

    GetBookingChangeService(OwnSeatHoldReader ownSeatHoldReader, EventForSaleReader eventForSaleReader, ChangingTickets changingTickets,
            Clock clock) {
        this.ownSeatHoldReader = ownSeatHoldReader;
        this.eventForSaleReader = eventForSaleReader;
        this.changingTickets = changingTickets;
        this.clock = clock;
    }

    @Override
    public BookingChangeResult get(GetSeatHoldQuery query) {
        Instant now = clock.instant();
        SeatHold hold = ownSeatHoldReader.read(query.account(), query.holdId());
        long bookingId = ChangingTickets.replacementOf(hold).bookingId();
        hold.requireReadyToPayAt(now);
        TicketsOnSale texts = new TicketsOnSale(eventForSaleReader.read(hold.eventId()));
        BookingChange change = changingTickets.read(texts.sale(), hold, now).change();
        List<ChangedTicketResult> tickets = IntStream.range(0, change.tickets().size())
                .mapToObj(index -> ticketOf(texts, hold, change.tickets().get(index), hold.tickets().get(index)))
                .toList();
        List<ConsentResult> consents = texts.sale().consentsFor(hold).required().stream()
                .map(consent -> new ConsentResult(consent.item(), consent.text())).toList();
        return new BookingChangeResult(query.holdId(), bookingId, BookingNoticeText.eventTitleOf(texts.sale()), hold.timeLeftAt(now).toSeconds(),
                tickets, change.refundAmount().won(), change.paymentAmount().won(), change.returnedToAudience().won(),
                change.additionalPayment().won(), consents);
    }

    private static ChangedTicketResult ticketOf(TicketsOnSale texts, SeatHold hold, BookingChange.ChangedTicket changed, HeldTicket held) {
        return new ChangedTicketResult(texts.labelOf(changed.replaced()), texts.sessionsOf(changed.replaced()),
                TicketRefundLines.of(changed.replaced(), changed.refund()), texts.sale().placeOf(held), texts.sessionsAt(hold.sessionIds()),
                changed.newPrice().basePrice().won(), changed.newPrice().discountKind(), changed.newPrice().price().won());
    }
}
