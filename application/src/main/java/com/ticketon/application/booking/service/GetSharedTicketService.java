package com.ticketon.application.booking.service;

import com.ticketon.application.booking.port.in.GetSharedTicketUseCase;
import com.ticketon.application.booking.port.in.SharedTicketResult;
import com.ticketon.application.booking.port.out.BookingRepository;
import com.ticketon.application.ticket.port.out.TicketRepository;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.event.EventStatus;
import com.ticketon.domain.ticket.QrKey;
import com.ticketon.domain.ticket.Ticket;
import com.ticketon.domain.ticket.TicketErrorCode;
import com.ticketon.domain.ticket.TicketParentKind;
import com.ticketon.domain.ticket.TicketTransferNotice;
import java.time.Clock;
import java.util.Optional;
import org.springframework.stereotype.Service;

/** 공유 링크를 연다. 옛 열쇠로도 찾아 "재발행으로 바뀐 티켓"이라고 알린다. */
@Service
public class GetSharedTicketService implements GetSharedTicketUseCase {

    private final TicketRepository ticketRepository;
    private final BookingRepository bookingRepository;
    private final EventForSaleReader eventForSaleReader;
    private final Clock clock;

    GetSharedTicketService(TicketRepository ticketRepository, BookingRepository bookingRepository, EventForSaleReader eventForSaleReader,
            Clock clock) {
        this.ticketRepository = ticketRepository;
        this.bookingRepository = bookingRepository;
        this.eventForSaleReader = eventForSaleReader;
        this.clock = clock;
    }

    @Override
    public SharedTicketResult get(String qrKey) {
        // 초대권 링크는 초대권을 만들 때 연다(docs/09)
        Ticket ticket = find(qrKey).filter(found -> found.parent().kind() == TicketParentKind.BOOKING)
                .orElseThrow(() -> new NotFoundException(TicketErrorCode.TICKET_NOT_FOUND));
        TicketsOnSale texts = new TicketsOnSale(
                eventForSaleReader.read(bookingRepository.findById(ticket.parent().id()).orElseThrow().eventId()));
        // 행사가 종료로 넘어가기 전이라도 이 티켓의 회차가 모두 끝났으면 링크도 끝난다
        EventStatus eventStatus = texts.hasEnded(ticket, clock.instant()) ? EventStatus.ENDED : texts.sale().event().status();
        return ticket.shareLinkInvalidReason(new QrKey(qrKey), eventStatus)
                .<SharedTicketResult>map(SharedTicketResult.Invalid::new)
                .orElseGet(() -> new SharedTicketResult.Usable(texts.faceOf(ticket), TicketTransferNotice.TEXT));
    }

    private Optional<Ticket> find(String qrKey) {
        if (!QrKey.isValid(qrKey)) {
            return Optional.empty();
        }
        QrKey key = new QrKey(qrKey);
        return ticketRepository.findByCurrentQrKey(key).or(() -> ticketRepository.findByPreviousQrKey(key));
    }
}
