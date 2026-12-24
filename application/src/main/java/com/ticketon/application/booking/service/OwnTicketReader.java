package com.ticketon.application.booking.service;

import com.ticketon.application.booking.port.out.BookingRepository;
import com.ticketon.application.ticket.port.out.TicketRepository;
import com.ticketon.domain.ticket.Ticket;
import com.ticketon.domain.ticket.TicketParentKind;
import java.util.List;
import org.springframework.stereotype.Component;

/** 그 관객이 그 행사에서 돈을 내고 산 티켓을 찾는다 — 1인 총 매수와 회차 선택 제약에서 센다. 초대권은 세지 않는다(docs/06 "집계 기준"). */
@Component
class OwnTicketReader {

    private final BookingRepository bookingRepository;
    private final TicketRepository ticketRepository;

    OwnTicketReader(BookingRepository bookingRepository, TicketRepository ticketRepository) {
        this.bookingRepository = bookingRepository;
        this.ticketRepository = ticketRepository;
    }

    /** 취소된 티켓도 들어 있다 — 셀지는 예매 자격 판정이 가른다. */
    List<Ticket> ticketsIn(long eventId, long audienceAccountId) {
        List<Long> bookingIds = bookingRepository.findPaidIds(eventId, audienceAccountId);
        return bookingIds.isEmpty() ? List.of() : ticketRepository.findByParents(TicketParentKind.BOOKING, bookingIds);
    }
}
