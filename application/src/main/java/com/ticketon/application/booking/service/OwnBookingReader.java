package com.ticketon.application.booking.service;

import com.ticketon.application.booking.port.out.BookingRepository;
import com.ticketon.application.ticket.port.out.TicketRepository;
import com.ticketon.domain.account.AccountRef;
import com.ticketon.domain.booking.Booking;
import com.ticketon.domain.booking.BookingErrorCode;
import com.ticketon.domain.booking.BookingNumber;
import com.ticketon.domain.booking.BookingPaymentStatus;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.error.PermissionDeniedException;
import com.ticketon.domain.ticket.Ticket;
import com.ticketon.domain.ticket.TicketErrorCode;
import com.ticketon.domain.ticket.TicketParentKind;
import java.util.Optional;
import org.springframework.stereotype.Component;

/** 그 관객의 예매 건을 읽는다. 다른 관객의 것은 없는 것과 같게 답한다. 잠그지 않는다. */
@Component
class OwnBookingReader {

    private final BookingRepository bookingRepository;
    private final TicketRepository ticketRepository;

    OwnBookingReader(BookingRepository bookingRepository, TicketRepository ticketRepository) {
        this.bookingRepository = bookingRepository;
        this.ticketRepository = ticketRepository;
    }

    /** 산 티켓과 그 예매 건. */
    record OwnTicket(Ticket ticket, Booking booking) {
    }

    /**
     * @throws NotFoundException         없는 티켓이면({@link TicketErrorCode#TICKET_NOT_FOUND})
     * @throws PermissionDeniedException 산 사람이 아니면({@link TicketErrorCode#TICKET_NOT_OWNED}). 초대권은 산 사람이 없다 — 담당자와 받은 사람은 링크로
     *                                   본다(docs/09)
     */
    OwnTicket readByTicket(AccountRef account, long ticketId) {
        String detail = "티켓 " + ticketId + ", 계정 " + account.id();
        Ticket ticket = ticketRepository.findById(ticketId).orElseThrow(() -> new NotFoundException(TicketErrorCode.TICKET_NOT_FOUND, detail));
        return Optional.of(ticket)
                .filter(found -> found.parent().kind() == TicketParentKind.BOOKING)
                .map(found -> new OwnTicket(found, bookingRepository.findById(found.parent().id()).orElseThrow()))
                .filter(own -> own.booking().audienceAccountId() == account.id())
                .orElseThrow(() -> new PermissionDeniedException(TicketErrorCode.TICKET_NOT_OWNED, detail));
    }

    /** @throws NotFoundException 없거나 다른 관객의 것이거나 결제를 마치지 않았거나 변경의 새 결제면({@link BookingErrorCode#BOOKING_NOT_FOUND}) */
    Booking readPaid(AccountRef account, long bookingId) {
        return bookingRepository.findById(bookingId)
                .filter(booking -> booking.audienceAccountId() == account.id() && booking.status() == BookingPaymentStatus.PAID
                        && booking.replacement().isEmpty())
                .orElseThrow(() -> new NotFoundException(BookingErrorCode.BOOKING_NOT_FOUND, "예매 건 " + bookingId + ", 계정 " + account.id()));
    }

    /** @throws NotFoundException 없거나 다른 관객의 예매 건이면({@link BookingErrorCode#BOOKING_NOT_FOUND}) */
    Booking readByNumber(AccountRef account, String number) {
        Optional<Booking> found = BookingNumber.isValid(number) ? bookingRepository.findByNumber(new BookingNumber(number)) : Optional.empty();
        return found.filter(booking -> booking.audienceAccountId() == account.id())
                .orElseThrow(() -> new NotFoundException(BookingErrorCode.BOOKING_NOT_FOUND, "예매번호 조회, 계정 " + account.id()));
    }
}
