package com.ticketon.application.booking.service;

import com.ticketon.application.checkin.port.out.EntryRecordRepository;
import com.ticketon.domain.ticket.Ticket;
import java.util.Collection;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * 티켓으로 입장한 회차 — 입장한 티켓은 돌려주거나 바꾸지 않는다(docs/08 "취소 마감"). 티켓을 고치는 쪽은 티켓 줄을 잠근 뒤에 읽는다. 스캔도 같은 줄을 잠그므로 입장과
 * 취소가 겹쳐도 하나만 된다.
 */
@Component
class EnteredTickets {

    private final EntryRecordRepository entryRecordRepository;

    EnteredTickets(EntryRecordRepository entryRecordRepository) {
        this.entryRecordRepository = entryRecordRepository;
    }

    /** 티켓마다 들어간 회차. 들어간 적 없는 티켓은 없다. */
    Map<Long, Set<Long>> sessionsOf(Collection<Ticket> tickets) {
        return entryRecordRepository.findEnteredSessionIds(tickets.stream().map(ticket -> ticket.id().orElseThrow()).toList());
    }

    /** 한 번이라도 들어간 티켓의 id. */
    Set<Long> idsAmong(Collection<Ticket> tickets) {
        return sessionsOf(tickets).keySet();
    }
}
