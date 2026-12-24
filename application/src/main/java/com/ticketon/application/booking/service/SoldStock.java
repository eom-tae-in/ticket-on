package com.ticketon.application.booking.service;

import com.ticketon.application.inventory.port.out.SeatHoldingPort;
import com.ticketon.domain.event.EventSchedule;
import com.ticketon.domain.ticket.Ticket;
import com.ticketon.domain.ticket.TicketSession;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.stereotype.Component;

/**
 * 취소된 티켓의 자리를 바로 다시 판다(docs/08 "취소 직후"). 여러 줄을 회차 → 좌석 → 구역 id 순서로 만져 선점({@link HeldStock})과 교착하지 않게 한다.
 */
@Component
class SoldStock {

    private final SeatHoldingPort seatHoldingPort;

    SoldStock(SeatHoldingPort seatHoldingPort) {
        this.seatHoldingPort = seatHoldingPort;
    }

    /**
     * 자리를 돌린다. 포기한 날의 자리는 포기할 때 이미 풀었고, 취소된 회차의 자리는 다시 팔지 않으므로 뺀다.
     *
     * @param tickets 이번에 취소한 한 행사의 티켓 — 예매 건이 여럿이어도 함께 넘긴다
     * @throws IllegalStateException 재고가 그 티켓의 자리로 적혀 있지 않으면 — 티켓과 재고가 어긋난 것이라 되돌린다
     */
    void giveBack(EventSchedule schedule, List<Ticket> tickets) {
        Map<Long, List<Ticket>> bySession = new TreeMap<>();
        for (Ticket ticket : tickets) {
            ticket.sessions().stream()
                    .filter(session -> !session.isForfeited())
                    .map(TicketSession::sessionId)
                    .filter(sessionId -> !schedule.session(sessionId).isCancelled())
                    .forEach(sessionId -> bySession.computeIfAbsent(sessionId, _ -> new ArrayList<>()).add(ticket));
        }
        bySession.forEach(this::giveBackIn);
    }

    /**
     * 묶음권에서 포기한 하루의 자리만 돌린다(docs/07 "포기한 날의 자리는 바로 다시 팔립니다"). 나머지 날의 자리는 그대로다.
     *
     * @throws IllegalStateException 재고가 그 티켓의 자리로 적혀 있지 않으면
     */
    void giveBackDay(Ticket bundleTicket, long sessionId) {
        giveBackIn(sessionId, List.of(bundleTicket));
    }

    private void giveBackIn(long sessionId, List<Ticket> tickets) {
        tickets.stream().filter(ticket -> ticket.seatId().isPresent())
                .sorted(Comparator.comparingLong(ticket -> ticket.seatId().getAsLong()))
                .forEach(ticket -> requireReturned(seatHoldingPort.returnSoldSeat(sessionId, ticket.seatId().getAsLong(),
                        ticket.id().orElseThrow()), "회차 " + sessionId + ", 티켓 " + ticket.number()));
        Map<Long, Integer> countByZone = new TreeMap<>();
        tickets.stream().filter(ticket -> ticket.seatId().isEmpty()).forEach(ticket -> countByZone.merge(ticket.zoneId(), 1, Integer::sum));
        countByZone.forEach((zoneId, count) -> requireReturned(seatHoldingPort.returnSoldQuantity(sessionId, zoneId, count),
                "회차 " + sessionId + ", 구역 " + zoneId + ", " + count + "매"));
    }

    private static void requireReturned(boolean returned, String detail) {
        if (!returned) {
            throw new IllegalStateException("판 자리가 재고에 없습니다: " + detail);
        }
    }
}
