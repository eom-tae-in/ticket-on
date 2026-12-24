package com.ticketon.application.booking.service;

import com.ticketon.application.booking.port.in.CancellationFormResult;
import com.ticketon.application.booking.port.in.CancellationFormResult.BookingChoices;
import com.ticketon.application.booking.port.in.CancellationFormResult.Choice;
import com.ticketon.application.booking.port.in.GetCancellationFormQuery;
import com.ticketon.application.booking.port.in.GetCancellationFormUseCase;
import com.ticketon.application.booking.port.out.BookingRepository;
import com.ticketon.application.event.port.out.PerformerChangeRepository;
import com.ticketon.application.ticket.port.out.TicketRepository;
import com.ticketon.domain.booking.Booking;
import com.ticketon.domain.booking.BookingErrorCode;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.event.PerformerChange;
import com.ticketon.domain.ticket.Ticket;
import com.ticketon.domain.ticket.TicketParentKind;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Service;

/** 취소 화면을 채운다. 잠그지 않는다 — 취소할 때 다시 계산한다. */
@Service
public class GetCancellationFormService implements GetCancellationFormUseCase {

    private final EventForSaleReader eventForSaleReader;
    private final BookingRepository bookingRepository;
    private final TicketRepository ticketRepository;
    private final ChangingTickets changingTickets;
    private final EnteredTickets enteredTickets;
    private final PerformerChangeRepository performerChangeRepository;
    private final Clock clock;

    GetCancellationFormService(EventForSaleReader eventForSaleReader, BookingRepository bookingRepository, TicketRepository ticketRepository,
            ChangingTickets changingTickets, EnteredTickets enteredTickets,
            PerformerChangeRepository performerChangeRepository, Clock clock) {
        this.eventForSaleReader = eventForSaleReader;
        this.bookingRepository = bookingRepository;
        this.ticketRepository = ticketRepository;
        this.changingTickets = changingTickets;
        this.enteredTickets = enteredTickets;
        this.performerChangeRepository = performerChangeRepository;
        this.clock = clock;
    }

    @Override
    public CancellationFormResult get(GetCancellationFormQuery query) {
        TicketsOnSale texts = new TicketsOnSale(eventForSaleReader.read(query.publicAddress()));
        Instant now = clock.instant();
        List<PerformerChange> performerChanges = performerChangeRepository.findByEvent(texts.sale().eventId());
        List<BookingChoices> bookings = bookingRepository.findPaidIds(texts.sale().eventId(), query.account().id()).stream()
                .map(bookingId -> choicesOf(texts, bookingRepository.findById(bookingId).orElseThrow(), performerChanges, now))
                .filter(booking -> !booking.choices().isEmpty())
                .toList();
        if (bookings.isEmpty()) {
            throw new NotFoundException(BookingErrorCode.BOOKING_NOT_FOUND,
                    "취소할 티켓 없음: 행사 " + texts.sale().eventId() + ", 계정 " + query.account().id());
        }
        return new CancellationFormResult(BookingNoticeText.eventTitleOf(texts.sale()), bookings);
    }

    private BookingChoices choicesOf(TicketsOnSale texts, Booking booking, List<PerformerChange> performerChanges, Instant now) {
        long bookingId = booking.id().orElseThrow();
        List<Ticket> tickets = ticketRepository.findByParent(TicketParentKind.BOOKING, bookingId);
        TicketPayments payments = changingTickets.paymentsOf(booking);
        List<Choice> choices = CancellationChoice.of(texts.sale(), payments, tickets,
                        enteredTickets.idsAmong(tickets), now).stream()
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
