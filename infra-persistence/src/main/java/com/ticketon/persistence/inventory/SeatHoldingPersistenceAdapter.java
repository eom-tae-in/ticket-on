package com.ticketon.persistence.inventory;

import static com.ticketon.persistence.jooq.Tables.QUANTITY_ZONE_STOCK;
import static com.ticketon.persistence.jooq.Tables.SEAT_STOCK;

import com.ticketon.application.inventory.port.out.SeatHoldingPort;
import com.ticketon.domain.inventory.SeatSaleStatus;
import com.ticketon.domain.inventory.SeatStock;
import java.util.List;
import java.util.Set;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.impl.DSL;
import org.springframework.stereotype.Component;

/**
 * 관객의 선점이 자리를 잡고 · 풀고 · 파는 어댑터(seat_stock · quantity_zone_stock — V29) — 모두 조건부 갱신이다(docs/rules/persistence.md
 * "동시성"). PostgreSQL은 같은 줄을 고치는 앞의 트랜잭션이 끝나기를 기다렸다가 <b>조건을 다시 본다</b>(READ COMMITTED) — 앞이 커밋했으면 뒤의 조건이
 * 어긋나 바뀐 줄이 0이고, 앞이 되돌렸으면 뒤가 잡는다.
 */
@Component
public class SeatHoldingPersistenceAdapter implements SeatHoldingPort {

    /** 잔여 = 정원 − 판매 − 선점 − (관계자 확보 수와 초대 발권 수 중 큰 쪽). 도메인 QuantityZoneStock#remaining과 같은 식이다. */
    private static final Field<Integer> REMAINING = QUANTITY_ZONE_STOCK.CAPACITY
            .minus(QUANTITY_ZONE_STOCK.SOLD_COUNT)
            .minus(QUANTITY_ZONE_STOCK.HELD_COUNT)
            .minus(DSL.greatest(QUANTITY_ZONE_STOCK.STAFF_RESERVED_COUNT, QUANTITY_ZONE_STOCK.INVITED_COUNT));

    private final DSLContext dsl;

    public SeatHoldingPersistenceAdapter(DSLContext dsl) {
        this.dsl = dsl;
    }

    @Override
    public List<SeatStock> holdSeats(long sessionId, Set<Long> seatIds, long holdId) {
        if (seatIds.isEmpty()) {
            throw new IllegalArgumentException("잡을 좌석이 없습니다: 회차 " + sessionId);
        }
        Condition requested = SEAT_STOCK.SESSION_ID.eq(sessionId).and(SEAT_STOCK.SEAT_ID.in(seatIds));
        if (seatIds.size() > 1) {
            // 여러 줄을 고치는 UPDATE는 잠그는 순서를 정할 수 없다. 겹치는 좌석을 서로 다른 순서로 잡아 교착하지 않게 id 순으로 먼저 잠근다
            dsl.select(SEAT_STOCK.SEAT_ID).from(SEAT_STOCK).where(requested).orderBy(SEAT_STOCK.SEAT_ID).forUpdate().execute();
        }
        Set<Long> held = dsl.update(SEAT_STOCK)
                .set(SEAT_STOCK.STATUS, SeatSaleStatus.HELD.name())
                .set(SEAT_STOCK.HOLD_ID, holdId)
                .where(requested)
                .and(SEAT_STOCK.STATUS.eq(SeatSaleStatus.AVAILABLE.name()))
                .returningResult(SEAT_STOCK.SEAT_ID)
                .fetchSet(SEAT_STOCK.SEAT_ID);
        if (held.size() == seatIds.size()) {
            return List.of();
        }
        List<SeatStock> current = dsl.selectFrom(SEAT_STOCK).where(requested).orderBy(SEAT_STOCK.SEAT_ID).fetch(StockRows::toSeatStock);
        List<SeatStock> lost = current.stream().filter(seat -> !seat.isHeldBy(holdId)).toList();
        boolean unknownSeat = current.size() < seatIds.size();
        if ((unknownSeat || !lost.isEmpty()) && !held.isEmpty()) {
            // 방금 잡은 것만 되돌린다 — 이 트랜잭션이 줄을 쥐고 있어 다른 관객에게는 잡힌 적이 없는 것과 같다
            dsl.update(SEAT_STOCK)
                    .set(SEAT_STOCK.STATUS, SeatSaleStatus.AVAILABLE.name())
                    .setNull(SEAT_STOCK.HOLD_ID)
                    .where(SEAT_STOCK.SESSION_ID.eq(sessionId))
                    .and(SEAT_STOCK.SEAT_ID.in(held))
                    .execute();
        }
        if (unknownSeat) {
            throw new IllegalArgumentException("재고가 없는 좌석이 있습니다: 회차 " + sessionId + ", 좌석 " + seatIds);
        }
        return lost;
    }

    @Override
    public boolean releaseSeat(long sessionId, long seatId, long holdId) {
        return release(SEAT_STOCK.SESSION_ID.eq(sessionId).and(SEAT_STOCK.SEAT_ID.eq(seatId)).and(SEAT_STOCK.HOLD_ID.eq(holdId))) == 1;
    }

    @Override
    public int releaseSeats(long holdId) {
        return release(SEAT_STOCK.HOLD_ID.eq(holdId));
    }

    @Override
    public boolean sellSeat(long sessionId, long seatId, long holdId, long ticketId) {
        return dsl.update(SEAT_STOCK)
                .set(SEAT_STOCK.STATUS, SeatSaleStatus.SOLD.name())
                .setNull(SEAT_STOCK.HOLD_ID)
                .set(SEAT_STOCK.TICKET_ID, ticketId)
                .where(SEAT_STOCK.SESSION_ID.eq(sessionId))
                .and(SEAT_STOCK.SEAT_ID.eq(seatId))
                .and(SEAT_STOCK.STATUS.eq(SeatSaleStatus.HELD.name()))
                .and(SEAT_STOCK.HOLD_ID.eq(holdId))
                .execute() == 1;
    }

    @Override
    public boolean holdQuantity(long sessionId, long zoneId, int count) {
        requireCount(count);
        return dsl.update(QUANTITY_ZONE_STOCK)
                .set(QUANTITY_ZONE_STOCK.HELD_COUNT, QUANTITY_ZONE_STOCK.HELD_COUNT.plus(count))
                .where(row(sessionId, zoneId))
                .and(REMAINING.ge(count))
                .execute() == 1;
    }

    @Override
    public boolean releaseQuantity(long sessionId, long zoneId, int count) {
        requireCount(count);
        return dsl.update(QUANTITY_ZONE_STOCK)
                .set(QUANTITY_ZONE_STOCK.HELD_COUNT, QUANTITY_ZONE_STOCK.HELD_COUNT.minus(count))
                .where(row(sessionId, zoneId))
                .and(QUANTITY_ZONE_STOCK.HELD_COUNT.ge(count))
                .execute() == 1;
    }

    @Override
    public boolean sellQuantity(long sessionId, long zoneId, int count) {
        requireCount(count);
        return dsl.update(QUANTITY_ZONE_STOCK)
                .set(QUANTITY_ZONE_STOCK.HELD_COUNT, QUANTITY_ZONE_STOCK.HELD_COUNT.minus(count))
                .set(QUANTITY_ZONE_STOCK.SOLD_COUNT, QUANTITY_ZONE_STOCK.SOLD_COUNT.plus(count))
                .where(row(sessionId, zoneId))
                .and(QUANTITY_ZONE_STOCK.HELD_COUNT.ge(count))
                .execute() == 1;
    }

    @Override
    public void lock(long sessionId, Set<Long> seatIds, Set<Long> quantityZoneIds) {
        dsl.select(SEAT_STOCK.SEAT_ID).from(SEAT_STOCK)
                .where(SEAT_STOCK.SESSION_ID.eq(sessionId)).and(SEAT_STOCK.SEAT_ID.in(seatIds))
                .orderBy(SEAT_STOCK.SEAT_ID).forUpdate().execute();
        dsl.select(QUANTITY_ZONE_STOCK.ZONE_ID).from(QUANTITY_ZONE_STOCK)
                .where(QUANTITY_ZONE_STOCK.SESSION_ID.eq(sessionId)).and(QUANTITY_ZONE_STOCK.ZONE_ID.in(quantityZoneIds))
                .orderBy(QUANTITY_ZONE_STOCK.ZONE_ID).forUpdate().execute();
    }

    @Override
    public boolean returnSoldSeat(long sessionId, long seatId, long ticketId) {
        return dsl.update(SEAT_STOCK)
                .set(SEAT_STOCK.STATUS, SeatSaleStatus.AVAILABLE.name())
                .setNull(SEAT_STOCK.TICKET_ID)
                .where(SEAT_STOCK.SESSION_ID.eq(sessionId))
                .and(SEAT_STOCK.SEAT_ID.eq(seatId))
                .and(SEAT_STOCK.STATUS.eq(SeatSaleStatus.SOLD.name()))
                .and(SEAT_STOCK.TICKET_ID.eq(ticketId))
                .execute() == 1;
    }

    @Override
    public boolean returnSoldQuantity(long sessionId, long zoneId, int count) {
        requireCount(count);
        return dsl.update(QUANTITY_ZONE_STOCK)
                .set(QUANTITY_ZONE_STOCK.SOLD_COUNT, QUANTITY_ZONE_STOCK.SOLD_COUNT.minus(count))
                .where(row(sessionId, zoneId))
                .and(QUANTITY_ZONE_STOCK.SOLD_COUNT.ge(count))
                .execute() == 1;
    }

    private int release(Condition heldRows) {
        return dsl.update(SEAT_STOCK)
                .set(SEAT_STOCK.STATUS, SeatSaleStatus.AVAILABLE.name())
                .setNull(SEAT_STOCK.HOLD_ID)
                .where(heldRows)
                .and(SEAT_STOCK.STATUS.eq(SeatSaleStatus.HELD.name()))
                .execute();
    }

    private static Condition row(long sessionId, long zoneId) {
        return QUANTITY_ZONE_STOCK.SESSION_ID.eq(sessionId).and(QUANTITY_ZONE_STOCK.ZONE_ID.eq(zoneId));
    }

    private static void requireCount(int count) {
        if (count < 1) {
            throw new IllegalArgumentException("수량은 1 이상이어야 합니다: " + count);
        }
    }
}
