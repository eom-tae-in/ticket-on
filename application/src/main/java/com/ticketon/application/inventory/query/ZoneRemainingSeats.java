package com.ticketon.application.inventory.query;

import com.ticketon.domain.inventory.RemainingSeats;
import java.util.Objects;

/** 한 회차 한 구역의 잔여. */
public record ZoneRemainingSeats(long sessionId, long zoneId, RemainingSeats seats) {

    public ZoneRemainingSeats {
        Objects.requireNonNull(seats, "seats");
    }
}
