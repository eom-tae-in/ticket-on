package com.ticketon.application.booking.service;

import com.ticketon.application.inventory.port.out.SeatHoldingPort;
import com.ticketon.domain.booking.HeldTicket;
import com.ticketon.domain.booking.SeatHold;
import com.ticketon.domain.error.ConflictException;
import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.inventory.InventoryErrorCode;
import com.ticketon.domain.inventory.SeatSaleStatus;
import com.ticketon.domain.inventory.SeatStock;
import com.ticketon.domain.ticket.Ticket;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import org.springframework.stereotype.Component;

/**
 * 선점의 자리를 재고에서 잡고 푼다. 묶음권은 고른 회차마다 같은 수를 잡고 푼다. 여러 줄을 회차 → 좌석(구역) id 순서로 만져 교착하지 않게 한다. 부르는
 * 흐름이 선점 줄을 잠근 트랜잭션 안에서 돈다.
 */
@Component
class HeldStock {

    private final SeatHoldingPort seatHoldingPort;

    HeldStock(SeatHoldingPort seatHoldingPort) {
        this.seatHoldingPort = seatHoldingPort;
    }

    /**
     * 좌석 하나를 잡는다.
     *
     * @throws ConflictException      다른 관객이 먼저 잡았거나 팔렸으면({@link InventoryErrorCode#SEAT_ALREADY_TAKEN})
     * @throws RuleViolationException 판매 제외 · 초대권 좌석이면({@link InventoryErrorCode#SEAT_NOT_FOR_SALE})
     */
    void holdSeat(SeatHold hold, long seatId) {
        long sessionId = hold.sessionIds().getFirst();
        List<SeatStock> lost = seatHoldingPort.holdSeats(sessionId, Set.of(seatId), hold.id().orElseThrow());
        if (lost.isEmpty()) {
            return;
        }
        SeatSaleStatus status = lost.getFirst().status();
        String detail = "회차 " + sessionId + ", 좌석 " + seatId + ", " + status;
        if (status == SeatSaleStatus.HELD || status == SeatSaleStatus.SOLD) {
            throw new ConflictException(InventoryErrorCode.SEAT_ALREADY_TAKEN, detail);
        }
        throw new RuleViolationException(InventoryErrorCode.SEAT_NOT_FOR_SALE, detail);
    }

    /**
     * 수량형 매수를 바꾼다 — 다른 구역에서 놓은 만큼 풀고 새로 담은 만큼 잡는다. 구역을 바꾸는 두 관객이 서로의 구역을 기다리지 않게 회차마다 구역 id
     * 순서로 만진다. 한 회차라도 모자라면 던져 모두 되돌린다.
     *
     * @param released 놓은 티켓 — 모두 수량형
     * @param added    그 구역에서 더 잡을 수. 0이면 풀기만 한다
     * @throws RuleViolationException 잔여가 모자라면({@link InventoryErrorCode#REMAINING_NOT_ENOUGH})
     * @throws IllegalStateException  재고가 그 선점의 자리로 적혀 있지 않으면
     */
    void changeQuantity(SeatHold hold, List<HeldTicket> released, long zoneId, int added) {
        Map<Long, Integer> changeByZone = new TreeMap<>();
        released.forEach(ticket -> changeByZone.merge(ticket.zoneId(), -1, Integer::sum));
        if (added > 0) {
            changeByZone.merge(zoneId, added, Integer::sum);
        }
        for (long sessionId : hold.sessionIds()) {
            changeByZone.forEach((changedZoneId, change) -> change(hold, sessionId, changedZoneId, change));
        }
    }

    private void change(SeatHold hold, long sessionId, long zoneId, int change) {
        String detail = "회차 " + sessionId + ", 구역 " + zoneId + ", " + Math.abs(change) + "매";
        if (change < 0) {
            requireHeld(seatHoldingPort.releaseQuantity(sessionId, zoneId, -change), hold.id().orElseThrow(), detail);
        } else if (change > 0 && !seatHoldingPort.holdQuantity(sessionId, zoneId, change)) {
            throw new RuleViolationException(InventoryErrorCode.REMAINING_NOT_ENOUGH, detail);
        }
    }

    /**
     * 놓은 티켓의 자리를 푼다.
     *
     * @throws IllegalStateException 재고가 그 선점의 자리로 적혀 있지 않으면 — 선점과 재고가 어긋난 것이라 되돌린다
     */
    void release(SeatHold hold, List<HeldTicket> released) {
        long holdId = hold.id().orElseThrow();
        Map<Long, Integer> countByZone = new TreeMap<>();
        List<Long> seatIds = released.stream().filter(ticket -> ticket.seatId().isPresent())
                .map(ticket -> ticket.seatId().getAsLong()).sorted().toList();
        released.stream().filter(ticket -> ticket.seatId().isEmpty()).forEach(ticket -> countByZone.merge(ticket.zoneId(), 1, Integer::sum));
        for (long sessionId : hold.sessionIds()) {
            for (long seatId : seatIds) {
                requireHeld(seatHoldingPort.releaseSeat(sessionId, seatId, holdId), holdId, "회차 " + sessionId + ", 좌석 " + seatId);
            }
            countByZone.forEach((zoneId, count) -> requireHeld(seatHoldingPort.releaseQuantity(sessionId, zoneId, count), holdId,
                    "회차 " + sessionId + ", 구역 " + zoneId + ", " + count + "매"));
        }
    }

    /**
     * 결제한 자리를 그 티켓들로 판다. 잠그는 순서는 {@link #release}와 같다.
     *
     * @throws SeatsLostException 잡아 둔 자리가 재고에 없으면
     */
    void sell(SeatHold hold, List<Ticket> tickets) {
        long holdId = hold.id().orElseThrow();
        List<Ticket> seated = tickets.stream().filter(ticket -> ticket.seatId().isPresent())
                .sorted(Comparator.comparingLong(ticket -> ticket.seatId().getAsLong())).toList();
        Map<Long, Integer> countByZone = new TreeMap<>();
        tickets.stream().filter(ticket -> ticket.seatId().isEmpty()).forEach(ticket -> countByZone.merge(ticket.zoneId(), 1, Integer::sum));
        for (long sessionId : hold.sessionIds()) {
            for (Ticket ticket : seated) {
                long seatId = ticket.seatId().getAsLong();
                requireSellable(seatHoldingPort.sellSeat(sessionId, seatId, holdId, ticket.id().orElseThrow()), holdId,
                        "회차 " + sessionId + ", 좌석 " + seatId);
            }
            countByZone.forEach((zoneId, count) -> requireSellable(seatHoldingPort.sellQuantity(sessionId, zoneId, count), holdId,
                    "회차 " + sessionId + ", 구역 " + zoneId + ", " + count + "매"));
        }
    }

    /** 승인은 났는데 자리를 확정하지 못했다 — 아직 남아 있는 자리만 푼다. */
    void releaseWhatRemains(SeatHold hold, List<HeldTicket> released) {
        seatHoldingPort.releaseSeats(hold.id().orElseThrow());
        Map<Long, Integer> countByZone = new TreeMap<>();
        released.stream().filter(ticket -> ticket.seatId().isEmpty()).forEach(ticket -> countByZone.merge(ticket.zoneId(), 1, Integer::sum));
        for (long sessionId : hold.sessionIds()) {
            countByZone.forEach((zoneId, count) -> seatHoldingPort.releaseQuantity(sessionId, zoneId, count));
        }
    }

    private static void requireSellable(boolean sold, long holdId, String detail) {
        if (!sold) {
            throw new SeatsLostException("선점 " + holdId + ", " + detail);
        }
    }

    private static void requireHeld(boolean held, long holdId, String detail) {
        if (!held) {
            throw new IllegalStateException("선점이 잡은 자리가 재고에 없습니다: 선점 " + holdId + ", " + detail);
        }
    }
}
