package com.ticketon.persistence.inventory;

import static com.ticketon.persistence.jooq.Tables.EVENT_SEAT;
import static com.ticketon.persistence.jooq.Tables.QUANTITY_ZONE_STOCK;
import static com.ticketon.persistence.jooq.Tables.SEAT_STOCK;

import com.ticketon.application.inventory.port.out.RemainingSeatsQueryPort;
import com.ticketon.application.inventory.query.ZoneRemainingSeats;
import com.ticketon.domain.inventory.RemainingSeats;
import com.ticketon.domain.inventory.SeatSaleStatus;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.impl.DSL;
import org.springframework.stereotype.Component;

/** 회차 · 구역마다의 잔여를 세는 어댑터(seat_stock · quantity_zone_stock — V29). */
@Component
public class RemainingSeatsQueryPersistenceAdapter implements RemainingSeatsQueryPort {

    private final DSLContext dsl;

    public RemainingSeatsQueryPersistenceAdapter(DSLContext dsl) {
        this.dsl = dsl;
    }

    @Override
    public List<ZoneRemainingSeats> remainingIn(Collection<Long> sessionIds) {
        if (sessionIds.isEmpty()) {
            return List.of();
        }
        List<ZoneRemainingSeats> zones = new ArrayList<>(designatedZones(sessionIds));
        zones.addAll(quantityZones(sessionIds));
        return zones;
    }

    /** 꺼진 좌석과 구역에 배정하지 않은 좌석은 팔지 않는 칸이라 세지 않는다. */
    private List<ZoneRemainingSeats> designatedZones(Collection<Long> sessionIds) {
        Field<Integer> remaining = countOf(SeatSaleStatus.AVAILABLE);
        Field<Integer> withheld = countOf(SeatSaleStatus.EXCLUDED, SeatSaleStatus.INVITED);
        return dsl.select(SEAT_STOCK.SESSION_ID, EVENT_SEAT.ZONE_ID, remaining, DSL.count(), withheld)
                .from(SEAT_STOCK)
                .join(EVENT_SEAT).on(EVENT_SEAT.ID.eq(SEAT_STOCK.SEAT_ID))
                .where(SEAT_STOCK.SESSION_ID.in(sessionIds))
                .and(EVENT_SEAT.ACTIVE)
                .and(EVENT_SEAT.ZONE_ID.isNotNull())
                .and(EVENT_SEAT.DELETED_AT.isNull())
                .groupBy(SEAT_STOCK.SESSION_ID, EVENT_SEAT.ZONE_ID)
                .fetch(row -> new ZoneRemainingSeats(row.value1(), row.value2(), RemainingSeats.of(row.value3(), row.value4(), row.value5())));
    }

    private List<ZoneRemainingSeats> quantityZones(Collection<Long> sessionIds) {
        return dsl.selectFrom(QUANTITY_ZONE_STOCK)
                .where(QUANTITY_ZONE_STOCK.SESSION_ID.in(sessionIds))
                .fetch(StockRows::toQuantityZoneStock)
                .stream()
                .map(stock -> new ZoneRemainingSeats(stock.sessionId(), stock.zoneId(), stock.remainingSeats()))
                .toList();
    }

    private static Field<Integer> countOf(SeatSaleStatus... statuses) {
        return DSL.count().filterWhere(SEAT_STOCK.STATUS.in(Arrays.stream(statuses).map(Enum::name).toList()));
    }
}
