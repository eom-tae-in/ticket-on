package com.ticketon.application.stats.port.in;

import com.ticketon.application.organizer.port.in.ActingStaff;
import java.util.Objects;

/** @param sessionId 볼 회차. null이면 가장 최근에 검표가 열린 회차, 아직 없으면 첫 회차다 */
public record GetEntryStatusQuery(ActingStaff actingStaff, long eventId, Long sessionId) {

    public GetEntryStatusQuery {
        Objects.requireNonNull(actingStaff, "actingStaff");
    }
}
