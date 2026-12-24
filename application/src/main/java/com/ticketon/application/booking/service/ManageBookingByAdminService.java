package com.ticketon.application.booking.service;

import com.ticketon.application.booking.port.in.BookingForAdminResult;
import com.ticketon.application.booking.port.in.BookingForAdminResult.AdminTicket;
import com.ticketon.application.booking.port.in.CancelTicketsCommand;
import com.ticketon.application.booking.port.in.CancellationFormResult.Choice;
import com.ticketon.application.booking.port.in.ManageBookingByAdminUseCase;
import com.ticketon.application.booking.port.out.BookingRepository;
import com.ticketon.application.booking.service.CancellationChoice.CancellationTime;
import com.ticketon.application.booking.service.TicketCancellationWriter.CancelledTickets;
import com.ticketon.application.notification.port.in.SendNotificationUseCase;
import com.ticketon.application.ticket.port.out.TicketRepository;
import com.ticketon.domain.booking.Booking;
import com.ticketon.domain.booking.BookingErrorCode;
import com.ticketon.domain.booking.BookingPaymentStatus;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.ticket.TicketParentKind;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** 관객의 취소({@link CancelTicketsService})와 같은 계산과 저장을 쓴다. 금액을 셈하는 시각과 취소 사유만 다르다. */
@Service
public class ManageBookingByAdminService implements ManageBookingByAdminUseCase {

    private final EventForSaleReader eventForSaleReader;
    private final BookingRepository bookingRepository;
    private final TicketRepository ticketRepository;
    private final CancellationChoicesReader choicesReader;
    private final TicketCancellationWriter cancellationWriter;
    private final SendNotificationUseCase sendNotificationUseCase;
    private final Clock clock;

    ManageBookingByAdminService(EventForSaleReader eventForSaleReader, BookingRepository bookingRepository, TicketRepository ticketRepository,
            CancellationChoicesReader choicesReader, TicketCancellationWriter cancellationWriter, SendNotificationUseCase sendNotificationUseCase,
            Clock clock) {
        this.eventForSaleReader = eventForSaleReader;
        this.bookingRepository = bookingRepository;
        this.ticketRepository = ticketRepository;
        this.choicesReader = choicesReader;
        this.cancellationWriter = cancellationWriter;
        this.sendNotificationUseCase = sendNotificationUseCase;
        this.clock = clock;
    }

    @Override
    public BookingForAdminResult read(long bookingId) {
        Booking booking = readPaid(bookingId);
        TicketsOnSale texts = new TicketsOnSale(eventForSaleReader.read(booking.eventId()));
        return new BookingForAdminResult(bookingId, booking.number().shown(), booking.eventId(), BookingNoticeText.eventTitleOf(texts.sale()),
                booking.audienceAccountId(), booking.paidAt().orElseThrow(), booking.amount().won(), texts.sale().bundleNameOf(booking),
                ticketRepository.findByParent(TicketParentKind.BOOKING, bookingId).stream()
                        .map(ticket -> new AdminTicket(ticket.id().orElseThrow(), texts.labelOf(ticket), texts.sessionsOf(ticket),
                                ticket.paidAmount().won(), ticket.cancellation().map(cancellation -> cancellation.reason().label()).orElse(null)))
                        .toList());
    }

    @Override
    public List<Choice> choices(long bookingId, Instant inquiredAt) {
        Booking booking = readPaid(bookingId);
        TicketsOnSale texts = new TicketsOnSale(eventForSaleReader.read(booking.eventId()));
        return choicesReader.read(texts, booking, new CancellationTime(inquiredAt, clock.instant())).choices();
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public Cancelled cancel(long bookingId, List<CancelTicketsCommand.Choice> choices, long expectedReturnAmount, Instant inquiredAt) {
        EventForSale sale = eventForSaleReader.read(readPaid(bookingId).eventId());
        CancelledTickets cancelled = cancellationWriter.cancelByAdmin(sale, bookingId, choices, expectedReturnAmount, inquiredAt);
        sendNotificationUseCase.send(TicketsCancelledNotice.of(sale, cancelled));
        return new Cancelled(cancelled.tickets().size(), cancelled.refundAmount().won() + cancelled.compensation().won(), cancelled.refunds());
    }

    /** 변경의 새 결제는 바꾼 예매 건에 딸린 것이라 따로 보지 않는다. */
    private Booking readPaid(long bookingId) {
        return bookingRepository.findById(bookingId)
                .filter(booking -> booking.status() == BookingPaymentStatus.PAID && booking.replacement().isEmpty())
                .orElseThrow(() -> new NotFoundException(BookingErrorCode.BOOKING_NOT_FOUND, "예매 건 " + bookingId));
    }
}
