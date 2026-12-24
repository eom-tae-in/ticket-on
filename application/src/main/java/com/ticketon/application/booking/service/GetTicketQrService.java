package com.ticketon.application.booking.service;

import com.ticketon.application.booking.port.in.GetTicketQrQuery;
import com.ticketon.application.booking.port.in.GetTicketQrUseCase;
import com.ticketon.application.booking.port.in.TicketQrResult;
import com.ticketon.application.booking.port.in.TicketQrResult.TicketQr;
import com.ticketon.application.booking.port.out.BookingRepository;
import com.ticketon.application.checkin.port.out.EntryRecordRepository;
import com.ticketon.application.ticket.port.out.TicketRepository;
import com.ticketon.domain.booking.Booking;
import com.ticketon.domain.error.ConflictException;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.error.PermissionDeniedException;
import com.ticketon.domain.ticket.Ticket;
import com.ticketon.domain.ticket.TicketErrorCode;
import com.ticketon.domain.ticket.TicketParentKind;
import com.ticketon.domain.ticket.TicketTransferNotice;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Service;

/** 산 사람에게 QR을 연다. */
@Service
public class GetTicketQrService implements GetTicketQrUseCase {

    private final TicketRepository ticketRepository;
    private final BookingRepository bookingRepository;
    private final EntryRecordRepository entryRecordRepository;
    private final EventForSaleReader eventForSaleReader;
    private final Clock clock;

    GetTicketQrService(TicketRepository ticketRepository, BookingRepository bookingRepository, EntryRecordRepository entryRecordRepository,
            EventForSaleReader eventForSaleReader, Clock clock) {
        this.ticketRepository = ticketRepository;
        this.bookingRepository = bookingRepository;
        this.entryRecordRepository = entryRecordRepository;
        this.eventForSaleReader = eventForSaleReader;
        this.clock = clock;
    }

    @Override
    public TicketQrResult get(GetTicketQrQuery query) {
        String detail = "티켓 " + query.ticketId() + ", 계정 " + query.account().id();
        Ticket opened = ticketRepository.findById(query.ticketId())
                .orElseThrow(() -> new NotFoundException(TicketErrorCode.TICKET_NOT_FOUND, detail));
        // 초대권은 산 사람이 없다 — 담당자와 받은 사람은 링크로 본다(docs/09)
        if (opened.parent().kind() != TicketParentKind.BOOKING) {
            throw new PermissionDeniedException(TicketErrorCode.TICKET_NOT_OWNED, detail);
        }
        Booking booking = bookingRepository.findById(opened.parent().id()).orElseThrow();
        if (booking.audienceAccountId() != query.account().id()) {
            throw new PermissionDeniedException(TicketErrorCode.TICKET_NOT_OWNED, detail);
        }
        if (opened.isCancelled()) {
            throw new ConflictException(TicketErrorCode.TICKET_QR_CANCELLED, detail);
        }
        Instant now = clock.instant();
        List<Ticket> ofBooking = ticketRepository.findByParent(TicketParentKind.BOOKING, opened.parent().id());
        TicketsOnSale texts = new TicketsOnSale(eventForSaleReader.read(booking.eventId()),
                entryRecordRepository.findEnteredSessionIds(ofBooking.stream().map(ticket -> ticket.id().orElseThrow()).toList()));
        if (texts.hasEnded(opened, now)) {
            throw new ConflictException(TicketErrorCode.TICKET_QR_ENDED, detail);
        }
        List<TicketQr> tickets = ofBooking.stream()
                .filter(ticket -> texts.displayOf(ticket, now).showsQrAndShareButtons())
                .map(ticket -> new TicketQr(ticket.id().orElseThrow(), ticket.qrKey().value(), texts.faceOf(ticket)))
                .toList();
        return new TicketQrResult(opened.parent().id(), tickets, TicketTransferNotice.TEXT);
    }
}
