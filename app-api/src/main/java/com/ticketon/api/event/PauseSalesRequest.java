package com.ticketon.api.event;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.NOT_REQUIRED;

import com.ticketon.domain.event.SalesPauseReason;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.Optional;

/**
 * 판매 중단 요청.
 *
 * @param reason 한 줄 사유
 */
@Schema(description = "판매 중단")
public record PauseSalesRequest(
        @Schema(description = "한 줄 사유 — 비워도 된다. 50자까지, 줄바꿈 없이", example = "좌석 배치를 다시 확인하고 있습니다",
                requiredMode = NOT_REQUIRED, nullable = true)
        @SalesPauseReasonRule
        String reason) {

    Optional<SalesPauseReason> toReason() {
        return SalesPauseReason.fromInput(reason);
    }
}
