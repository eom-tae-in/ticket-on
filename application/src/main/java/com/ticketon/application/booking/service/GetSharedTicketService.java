package com.ticketon.application.booking.service;

import com.ticketon.application.booking.port.in.GetSharedTicketUseCase;
import com.ticketon.application.booking.port.in.SharedTicketResult;
import com.ticketon.application.checkin.port.out.EntryRecordRepository;
import com.ticketon.application.ticket.port.out.TicketRepository;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.event.EventStatus;
import com.ticketon.domain.ticket.QrKey;
import com.ticketon.domain.ticket.Ticket;
import com.ticketon.domain.ticket.TicketErrorCode;
import com.ticketon.domain.ticket.TicketTransferNotice;
import java.time.Clock;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;

/** 공유 링크를 연다 — 산 티켓이든, 단체 초대의 담당자가 한 장씩 나눠 준 초대권이든(docs/09 "링크 구조"). 옛 열쇠로도 찾아 "재발행으로 바뀐 티켓"이라고 알린다. */
@Service
public class GetSharedTicketService implements GetSharedTicketUseCase {

    private final TicketRepository ticketRepository;
    private final EntryRecordRepository entryRecordRepository;
    private final EventForSaleReader eventForSaleReader;
    private final Clock clock;

    GetSharedTicketService(TicketRepository ticketRepository, EntryRecordRepository entryRecordRepository, EventForSaleReader eventForSaleReader,
            Clock clock) {
        this.ticketRepository = ticketRepository;
        this.entryRecordRepository = entryRecordRepository;
        this.eventForSaleReader = eventForSaleReader;
        this.clock = clock;
    }

    @Override
    public SharedTicketResult get(String qrKey) {
        Ticket ticket = find(qrKey).orElseThrow(() -> new NotFoundException(TicketErrorCode.TICKET_NOT_FOUND));
        long ticketId = ticket.id().orElseThrow();
        TicketsOnSale texts = new TicketsOnSale(eventForSaleReader.read(ticketRepository.eventIdOf(ticketId)),
                entryRecordRepository.findEnteredSessionIds(List.of(ticketId)));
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
