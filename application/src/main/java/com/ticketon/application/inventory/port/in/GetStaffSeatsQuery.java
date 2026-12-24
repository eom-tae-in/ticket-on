package com.ticketon.application.inventory.port.in;

import com.ticketon.application.organizer.port.in.ActingStaff;
import java.util.Objects;

/**
 * 회차별 관계자석 보기 입력.
 *
 * @param actingStaff 보는 운영진과 주최자
 * @param eventId     행사 id
 */
public record GetStaffSeatsQuery(ActingStaff actingStaff, long eventId) {

    public GetStaffSeatsQuery {
        Objects.requireNonNull(actingStaff, "actingStaff");
    }
}
