package com.ticketon.persistence.inventory;

import com.ticketon.domain.event.ZoneCapacity;
import com.ticketon.domain.inventory.QuantityZoneStock;
import com.ticketon.domain.inventory.SeatSaleStatus;
import com.ticketon.domain.inventory.SeatStock;
import com.ticketon.persistence.jooq.tables.records.QuantityZoneStockRecord;
import com.ticketon.persistence.jooq.tables.records.SeatStockRecord;

/** 재고 표의 줄 → 도메인 재고. */
final class StockRows {

    private StockRows() {
    }

    static SeatStock toSeatStock(SeatStockRecord row) {
        return SeatStock.restore(row.getSessionId(), row.getSeatId(), SeatSaleStatus.valueOf(row.getStatus()), row.getHoldId(),
                row.getTicketId(), row.getInvitedOnExcludedSeat());
    }

    static QuantityZoneStock toQuantityZoneStock(QuantityZoneStockRecord row) {
        return QuantityZoneStock.restore(row.getSessionId(), row.getZoneId(), ZoneCapacity.of(row.getCapacity()), row.getSoldCount(),
                row.getHeldCount(), row.getStaffReservedCount(), row.getInvitedCount());
    }
}
