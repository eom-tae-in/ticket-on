package com.ticketon.application.booking.service;

import com.ticketon.application.booking.port.in.CancellationFormResult.BookingChoices;
import com.ticketon.application.booking.port.in.CancellationFormResult.Choice;
import com.ticketon.application.booking.service.CancellationChoice.CancellationTime;
import com.ticketon.application.event.port.out.PerformerChangeRepository;
import com.ticketon.application.ticket.port.out.TicketRepository;
import com.ticketon.domain.booking.Booking;
import com.ticketon.domain.booking.BookingErrorCode;
import com.ticketon.domain.event.PerformerChange;
import com.ticketon.domain.ticket.Ticket;
import com.ticketon.domain.ticket.TicketParentKind;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Component;

/** 한 예매 건에서 취소를 고를 것과 환불을 읽는다. 관객의 취소 화면과 관리자의 대신 취소 화면이 함께 쓴다. 잠그지 않는다 — 취소할 때 다시 계산한다. */
@Component
class CancellationChoicesReader {

    private final TicketRepository ticketRepository;
    private final ChangingTickets changingTickets;
    private final EnteredTickets enteredTickets;
    private final PerformerChangeRepository performerChangeRepository;

    CancellationChoicesReader(TicketRepository ticketRepository, ChangingTickets changingTickets, EnteredTickets enteredTickets,
            PerformerChangeRepository performerChangeRepository) {
        this.ticketRepository = ticketRepository;
        this.changingTickets = changingTickets;
        this.enteredTickets = enteredTickets;
        this.performerChangeRepository = performerChangeRepository;
    }

    /** 취소되지 않은 티켓이 하나도 없으면 고를 것도 없다. */
    BookingChoices read(TicketsOnSale texts, Booking booking, CancellationTime at) {
        long bookingId = booking.id().orElseThrow();
        List<PerformerChange> performerChanges = performerChangeRepository.findByEvent(texts.sale().eventId());
        List<Ticket> tickets = ticketRepository.findByParent(TicketParentKind.BOOKING, bookingId);
        TicketPayments payments = changingTickets.paymentsOf(booking);
        List<Choice> choices = CancellationChoice.of(texts.sale(), payments, tickets,
                        enteredTickets.idsAmong(tickets), at).stream()
                .map(choice -> choiceOf(texts, choice, changesOf(choice.first(), payments, performerChanges)))
                .toList();
        return new BookingChoices(bookingId, booking.number().shown(), booking.paidAt().orElseThrow(), texts.sale().bundleNameOf(booking),
                choices);
    }

    private static Choice choiceOf(TicketsOnSale texts, CancellationChoice choice, List<String> performerChanges) {
        Ticket first = choice.first();
        return new Choice(first.id().orElseThrow(), choice.byQuantity() ? texts.zoneNameOf(first).value() : texts.labelOf(first),
                choice.byQuantity(), texts.sessionsOf(first), choice.cancellable().stream()
                        .map(cancellable -> TicketRefundLines.of(cancellable.ticket(), cancellable.refund())).toList(),
                choice.refusal().map(BookingErrorCode::message).orElse(null), performerChanges);
    }

    /** 이 표에 권리를 준 변경 — 산 뒤에 알린 것만이다. */
    private static List<String> changesOf(Ticket ticket, TicketPayments payments, List<PerformerChange> performerChanges) {
        if (!ticket.isCompensatedOnCancel()) {
            return List.of();
        }
        Instant purchasedAt = payments.paymentOf(ticket).paidAt().orElseThrow();
        return performerChanges.stream()
                .filter(change -> ticket.sessionIds().contains(change.sessionId()) && change.announcedAfter(purchasedAt))
                .map(PerformerChange::description)
                .toList();
    }
}
