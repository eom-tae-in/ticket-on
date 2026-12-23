package com.ticketon.application.event.port.in;

import com.ticketon.application.organizer.port.in.ActingStaff;
import com.ticketon.domain.event.SalesPauseReason;
import java.util.Objects;
import java.util.Optional;

/**
 * 판매 중단 입력.
 *
 * @param actingStaff 판매를 멈추는 운영진과 주최자
 * @param eventId     행사 id
 * @param reason      한 줄 사유. 적지 않았으면 비어 있다
 */
public record PauseSalesCommand(ActingStaff actingStaff, long eventId, Optional<SalesPauseReason> reason) {

    public PauseSalesCommand {
        Objects.requireNonNull(actingStaff, "actingStaff");
        Objects.requireNonNull(reason, "reason");
    }
}
