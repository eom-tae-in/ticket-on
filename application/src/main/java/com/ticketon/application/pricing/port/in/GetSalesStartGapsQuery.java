package com.ticketon.application.pricing.port.in;

import com.ticketon.application.organizer.port.in.ActingStaff;
import java.util.Objects;

/**
 * 판매 시작 전 검토 입력.
 *
 * @param actingStaff 보는 운영진과 주최자
 * @param eventId     행사 id
 */
public record GetSalesStartGapsQuery(ActingStaff actingStaff, long eventId) {

    public GetSalesStartGapsQuery {
        Objects.requireNonNull(actingStaff, "actingStaff");
    }
}
