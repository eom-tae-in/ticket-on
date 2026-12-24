package com.ticketon.persistence.inventory;

import static com.ticketon.persistence.jooq.Tables.QUANTITY_ZONE_STOCK;
import static com.ticketon.persistence.jooq.Tables.SEAT_STOCK;

import com.ticketon.application.inventory.port.out.InventoryRepository;
import com.ticketon.domain.inventory.EventInventory;
import com.ticketon.domain.inventory.QuantityZoneStock;
import com.ticketon.domain.inventory.SeatSaleStatus;
import com.ticketon.domain.inventory.SeatStock;
import com.ticketon.domain.inventory.SessionInventory;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.impl.DSL;
import org.springframework.stereotype.Component;

/**
 * 재고 저장소(seat_stock · quantity_zone_stock — V29) 어댑터.
 * <p>
 * 좌석이 많다 — 좌석 id 목록은 배열 하나로 묶어 넘기고(값마다 자리표시자를 두면 PostgreSQL의 상한 65,535개에 걸린다), 새 재고는 회차마다 한 문장으로
 * 넣는다. 잠글 때는 늘 회차 → 좌석(구역) id 순서다 — 관객의 선점({@link SeatHoldingPersistenceAdapter})과 순서가 같아야 교착하지 않는다.
 */
@Component
public class InventoryPersistenceAdapter implements InventoryRepository {

    private final DSLContext dsl;

    public InventoryPersistenceAdapter(DSLContext dsl) {
        this.dsl = dsl;
    }

    @Override
    public SessionInventory findBySessionId(long sessionId) {
        return SessionInventory.restore(sessionId,
                dsl.selectFrom(SEAT_STOCK)
                        .where(SEAT_STOCK.SESSION_ID.eq(sessionId))
                        .orderBy(SEAT_STOCK.SEAT_ID)
                        .fetch(StockRows::toSeatStock),
                dsl.selectFrom(QUANTITY_ZONE_STOCK)
                        .where(QUANTITY_ZONE_STOCK.SESSION_ID.eq(sessionId))
                        .orderBy(QUANTITY_ZONE_STOCK.ZONE_ID)
                        .fetch(StockRows::toQuantityZoneStock));
    }

    @Override
    public EventInventory findByEventId(long eventId) {
        return bySession(eventId,
                dsl.selectFrom(SEAT_STOCK)
                        .where(SEAT_STOCK.EVENT_ID.eq(eventId))
                        .orderBy(SEAT_STOCK.SESSION_ID, SEAT_STOCK.SEAT_ID)
                        .fetch(StockRows::toSeatStock),
                dsl.selectFrom(QUANTITY_ZONE_STOCK)
                        .where(QUANTITY_ZONE_STOCK.EVENT_ID.eq(eventId))
                        .orderBy(QUANTITY_ZONE_STOCK.SESSION_ID, QUANTITY_ZONE_STOCK.ZONE_ID)
                        .fetch(StockRows::toQuantityZoneStock));
    }

    @Override
    public EventInventory findSessionForUpdate(long eventId, long sessionId) {
        List<SeatStock> seats = lockSeats(SEAT_STOCK.EVENT_ID.eq(eventId).and(SEAT_STOCK.SESSION_ID.eq(sessionId)));
        List<QuantityZoneStock> zones = lockQuantityZones(
                QUANTITY_ZONE_STOCK.EVENT_ID.eq(eventId).and(QUANTITY_ZONE_STOCK.SESSION_ID.eq(sessionId)));
        // 좌석도 수량형 구역도 없는 행사의 회차는 재고 줄이 없다 — 그래도 회차는 있으므로 빈 재고로 담는다
        return EventInventory.of(eventId, List.of(SessionInventory.restore(sessionId, seats, zones)));
    }

    @Override
    public EventInventory findSeatsForUpdate(long eventId, List<Long> seatIds) {
        return bySession(eventId,
                lockSeats(SEAT_STOCK.EVENT_ID.eq(eventId).and(SEAT_STOCK.SEAT_ID.eq(DSL.any(array(seatIds))))), List.of());
    }

    @Override
    public EventInventory findQuantityZoneForUpdate(long eventId, long zoneId) {
        return bySession(eventId, List.of(),
                lockQuantityZones(QUANTITY_ZONE_STOCK.EVENT_ID.eq(eventId).and(QUANTITY_ZONE_STOCK.ZONE_ID.eq(zoneId))));
    }

    @Override
    public void addSession(long eventId, SessionInventory session) {
        addSeats(eventId, session.seats());
        addQuantityZones(eventId, session.quantityZones());
    }

    @Override
    public void addSeats(long eventId, List<SeatStock> seats) {
        if (!seats.stream().allMatch(SeatStock::isAvailable)) {
            throw new IllegalArgumentException("새 좌석 재고는 빈자리여야 합니다: 행사 " + eventId);
        }
        Field<Long> seatId = DSL.field(DSL.name("new_seat", "seat_id"), Long.class);
        seatIdsBySession(seats).forEach((sessionId, seatIds) -> dsl
                .insertInto(SEAT_STOCK, SEAT_STOCK.SESSION_ID, SEAT_STOCK.SEAT_ID, SEAT_STOCK.EVENT_ID, SEAT_STOCK.STATUS,
                        SEAT_STOCK.INVITED_ON_EXCLUDED_SEAT)
                .select(DSL.select(DSL.val(sessionId), seatId, DSL.val(eventId), DSL.val(SeatSaleStatus.AVAILABLE.name()), DSL.val(false))
                        .from(DSL.unnest(array(seatIds)).as("new_seat", "seat_id")))
                .execute());
    }

    @Override
    public void addQuantityZones(long eventId, List<QuantityZoneStock> quantityZones) {
        for (QuantityZoneStock stock : quantityZones) {
            dsl.insertInto(QUANTITY_ZONE_STOCK)
                    .set(QUANTITY_ZONE_STOCK.SESSION_ID, stock.sessionId())
                    .set(QUANTITY_ZONE_STOCK.ZONE_ID, stock.zoneId())
                    .set(QUANTITY_ZONE_STOCK.EVENT_ID, eventId)
                    .set(QUANTITY_ZONE_STOCK.CAPACITY, stock.capacity().seats())
                    .set(QUANTITY_ZONE_STOCK.SOLD_COUNT, stock.soldCount())
                    .set(QUANTITY_ZONE_STOCK.HELD_COUNT, stock.heldCount())
                    .set(QUANTITY_ZONE_STOCK.STAFF_RESERVED_COUNT, stock.staffReservedCount())
                    .set(QUANTITY_ZONE_STOCK.INVITED_COUNT, stock.invitedCount())
                    .execute();
        }
    }

    @Override
    public void updateCapacities(List<QuantityZoneStock> quantityZones) {
        for (QuantityZoneStock stock : quantityZones) {
            dsl.update(QUANTITY_ZONE_STOCK)
                    .set(QUANTITY_ZONE_STOCK.CAPACITY, stock.capacity().seats())
                    .where(QUANTITY_ZONE_STOCK.SESSION_ID.eq(stock.sessionId()))
                    .and(QUANTITY_ZONE_STOCK.ZONE_ID.eq(stock.zoneId()))
                    .execute();
        }
    }

    @Override
    public void updateSeats(List<SeatStock> seats) {
        dsl.batch(seats.stream()
                .map(stock -> dsl.update(SEAT_STOCK)
                        .set(SEAT_STOCK.STATUS, stock.status().name())
                        .set(SEAT_STOCK.HOLD_ID, boxed(stock.holdId()))
                        .set(SEAT_STOCK.TICKET_ID, boxed(stock.ticketId()))
                        .set(SEAT_STOCK.INVITED_ON_EXCLUDED_SEAT, stock.isInvitedOnExcludedSeat())
                        .where(SEAT_STOCK.SESSION_ID.eq(stock.sessionId()))
                        .and(SEAT_STOCK.SEAT_ID.eq(stock.seatId())))
                .toList()).execute();
    }

    @Override
    public void updateStaffShares(List<QuantityZoneStock> quantityZones) {
        for (QuantityZoneStock stock : quantityZones) {
            dsl.update(QUANTITY_ZONE_STOCK)
                    .set(QUANTITY_ZONE_STOCK.STAFF_RESERVED_COUNT, stock.staffReservedCount())
                    .set(QUANTITY_ZONE_STOCK.INVITED_COUNT, stock.invitedCount())
                    .where(QUANTITY_ZONE_STOCK.SESSION_ID.eq(stock.sessionId()))
                    .and(QUANTITY_ZONE_STOCK.ZONE_ID.eq(stock.zoneId()))
                    .execute();
        }
    }

    @Override
    public void removeSession(SessionInventory session) {
        dsl.deleteFrom(SEAT_STOCK).where(SEAT_STOCK.SESSION_ID.eq(session.sessionId())).execute();
        dsl.deleteFrom(QUANTITY_ZONE_STOCK).where(QUANTITY_ZONE_STOCK.SESSION_ID.eq(session.sessionId())).execute();
    }

    @Override
    public void removeSeats(List<SeatStock> seats) {
        seatIdsBySession(seats).forEach((sessionId, seatIds) -> dsl.deleteFrom(SEAT_STOCK)
                .where(SEAT_STOCK.SESSION_ID.eq(sessionId))
                .and(SEAT_STOCK.SEAT_ID.eq(DSL.any(array(seatIds))))
                .execute());
    }

    @Override
    public void replaceSeats(long eventId, List<SeatStock> seats) {
        dsl.deleteFrom(SEAT_STOCK).where(SEAT_STOCK.EVENT_ID.eq(eventId)).execute();
        List<SeatStock> taken = seats.stream().filter(stock -> !stock.isAvailable()).toList();
        addSeats(eventId, seats.stream().map(stock -> stock.isAvailable() ? stock
                : SeatStock.restore(stock.sessionId(), stock.seatId(), SeatSaleStatus.AVAILABLE, null, null, false)).toList());
        updateSeats(taken);
    }

    @Override
    public void removeQuantityZones(List<QuantityZoneStock> quantityZones) {
        for (QuantityZoneStock stock : quantityZones) {
            dsl.deleteFrom(QUANTITY_ZONE_STOCK)
                    .where(QUANTITY_ZONE_STOCK.SESSION_ID.eq(stock.sessionId()))
                    .and(QUANTITY_ZONE_STOCK.ZONE_ID.eq(stock.zoneId()))
                    .execute();
        }
    }

    private List<SeatStock> lockSeats(Condition condition) {
        return dsl.selectFrom(SEAT_STOCK)
                .where(condition)
                .orderBy(SEAT_STOCK.SESSION_ID, SEAT_STOCK.SEAT_ID)
                .forUpdate()
                .fetch(StockRows::toSeatStock);
    }

    private List<QuantityZoneStock> lockQuantityZones(Condition condition) {
        return dsl.selectFrom(QUANTITY_ZONE_STOCK)
                .where(condition)
                .orderBy(QUANTITY_ZONE_STOCK.SESSION_ID, QUANTITY_ZONE_STOCK.ZONE_ID)
                .forUpdate()
                .fetch(StockRows::toQuantityZoneStock);
    }

    private static EventInventory bySession(long eventId, List<SeatStock> seats, List<QuantityZoneStock> zones) {
        Map<Long, List<SeatStock>> seatsBySession = seats.stream().collect(Collectors.groupingBy(SeatStock::sessionId));
        Map<Long, List<QuantityZoneStock>> zonesBySession = zones.stream().collect(Collectors.groupingBy(QuantityZoneStock::sessionId));
        TreeSet<Long> sessionIds = new TreeSet<>(seatsBySession.keySet());
        sessionIds.addAll(zonesBySession.keySet());
        return EventInventory.of(eventId, sessionIds.stream()
                .map(sessionId -> SessionInventory.restore(sessionId, seatsBySession.getOrDefault(sessionId, List.of()),
                        zonesBySession.getOrDefault(sessionId, List.of())))
                .toList());
    }

    private static Map<Long, List<Long>> seatIdsBySession(List<SeatStock> seats) {
        return seats.stream().collect(Collectors.groupingBy(SeatStock::sessionId, TreeMap::new,
                Collectors.mapping(SeatStock::seatId, Collectors.toList())));
    }

    private static Long boxed(OptionalLong id) {
        return id.isPresent() ? id.getAsLong() : null;
    }

    private static Long[] array(List<Long> ids) {
        return ids.toArray(Long[]::new);
    }
}
