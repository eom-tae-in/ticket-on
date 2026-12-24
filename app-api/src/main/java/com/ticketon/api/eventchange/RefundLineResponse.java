package com.ticketon.api.eventchange;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.application.eventchange.port.in.CancellationImpact;
import io.swagger.v3.oas.annotations.media.Schema;

/** "R석 52장 × 40,000원 = 2,080,000원". */
@Schema(description = "구역과 금액이 같은 환불")
public record RefundLineResponse(
        @Schema(description = "구역 이름", example = "R석", requiredMode = REQUIRED)
        String zoneName,

        @Schema(description = "장수", example = "52", requiredMode = REQUIRED)
        int count,

        @Schema(description = "한 장에 돌려줄 돈(원)", example = "40000", requiredMode = REQUIRED)
        long unitAmount,

        @Schema(description = "합계(원)", example = "2080000", requiredMode = REQUIRED)
        long total) {

    static RefundLineResponse from(CancellationImpact.RefundLine line) {
        return new RefundLineResponse(line.zoneName(), line.count(), line.unitAmount(), line.total());
    }
}
