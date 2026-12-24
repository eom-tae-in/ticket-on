package com.ticketon.application.booking.service;

import com.ticketon.application.booking.port.in.CancellationFormResult;
import com.ticketon.application.booking.port.in.CancellationFormResult.BookingChoices;
import com.ticketon.application.booking.port.in.CancellationFormResult.Choice;
import com.ticketon.application.booking.port.in.CancellationFormResult.TicketRefundLine;
import com.ticketon.application.booking.port.in.GetCancellationFormQuery;
import com.ticketon.application.booking.port.in.GetCancellationFormUseCase;
import com.ticketon.application.booking.port.out.BookingRepository;
import com.ticketon.application.booking.service.CancellationChoice.RefundableTicket;
import com.ticketon.application.ticket.port.out.TicketRepository;
import com.ticketon.domain.booking.Booking;
import com.ticketon.domain.booking.BookingErrorCode;
import com.ticketon.domain.booking.TicketRefund;
import com.ticketon.domain.error.NotFoundException;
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
    private final EnteredTickets enteredTickets;
    private final Clock clock;

    GetCancellationFormService(EventForSaleReader eventForSaleReader, BookingRepository bookingRepository, TicketRepository ticketRepository,
            EnteredTickets enteredTickets, Clock clock) {
        this.eventForSaleReader = eventForSaleReader;
        this.bookingRepository = bookingRepository;
        this.ticketRepository = ticketRepository;
        this.enteredTickets = enteredTickets;
        this.clock = clock;
    }

    @Override
    public CancellationFormResult get(GetCancellationFormQuery query) {
        TicketsOnSale texts = new TicketsOnSale(eventForSaleReader.read(query.publicAddress()));
        Instant now = clock.instant();
        List<BookingChoices> bookings = bookingRepository.findPaidIds(texts.sale().eventId(), query.account().id()).stream()
                .map(bookingId -> choicesOf(texts, bookingRepository.findById(bookingId).orElseThrow(), now))
                .filter(booking -> !booking.choices().isEmpty())
                .toList();
        if (bookings.isEmpty()) {
            throw new NotFoundException(BookingErrorCode.BOOKING_NOT_FOUND,
                    "취소할 티켓 없음: 행사 " + texts.sale().eventId() + ", 계정 " + query.account().id());
        }
        return new CancellationFormResult(BookingNoticeText.eventTitleOf(texts.sale()), bookings);
    }

    private BookingChoices choicesOf(TicketsOnSale texts, Booking booking, Instant now) {
        long bookingId = booking.id().orElseThrow();
        List<Ticket> tickets = ticketRepository.findByParent(TicketParentKind.BOOKING, bookingId);
        List<Choice> choices = CancellationChoice.of(texts.sale(), booking, tickets, enteredTickets.idsAmong(tickets), now).stream()
                .map(choice -> choiceOf(texts, choice))
                .toList();
        return new BookingChoices(bookingId, booking.number().shown(), booking.paidAt().orElseThrow(), texts.sale().bundleNameOf(booking),
                choices);
    }

    private static Choice choiceOf(TicketsOnSale texts, CancellationChoice choice) {
        Ticket first = choice.first();
        return new Choice(first.id().orElseThrow(), choice.byQuantity() ? texts.zoneNameOf(first).value() : texts.labelOf(first),
                choice.byQuantity(), texts.sessionsOf(first), choice.cancellable().stream().map(GetCancellationFormService::lineOf).toList(),
                choice.refusal().map(BookingErrorCode::message).orElse(null));
    }

    private static TicketRefundLine lineOf(RefundableTicket refundable) {
        Ticket ticket = refundable.ticket();
        TicketRefund refund = refundable.refund();
        return new TicketRefundLine(ticket.paidAmount().won(), ticket.partiallyRefundedAmount().won(), ticket.appliedDiscountKind(),
                refund.viewingDate(), refund.daysBefore(), refund.deductionRate().value(), refund.deduction().won(),
                ticket.isExemptFromDeduction(), refund.refundAmount().won(), refund.compensation().won());
    }
}
