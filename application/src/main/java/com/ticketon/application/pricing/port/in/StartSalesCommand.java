package com.ticketon.application.pricing.port.in;

import com.ticketon.application.organizer.port.in.ActingStaff;
import java.util.Objects;

/**
 * 판매 시작 입력.
 *
 * @param actingStaff 판매를 시작하는 운영진과 주최자
 * @param eventId     행사 id
 */
public record StartSalesCommand(ActingStaff actingStaff, long eventId) {

    public StartSalesCommand {
        Objects.requireNonNull(actingStaff, "actingStaff");
    }
}
