package com.ticketon.api.event;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.application.pricing.port.in.StartSalesResult;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * 판매 시작 결과.
 *
 * @param started 판매를 시작했는지
 * @param status  지금 행사 상태
 * @param gaps    빠진 것
 */
@Schema(description = "판매 시작 결과")
public record StartSalesResponse(
        @Schema(description = "판매를 시작했는지 — false면 빠진 것이 있어 아무것도 바뀌지 않았다", requiredMode = REQUIRED)
        boolean started,

        @Schema(description = "지금 행사 상태 — 시작했으면 AWAITING_OPEN, 오픈 시각이 비었거나 지났으면 ON_SALE", requiredMode = REQUIRED)
        EventStatusCode status,

        @ArraySchema(arraySchema = @Schema(description = "빠진 것, 위저드 단계 순서. 시작했으면 비어 있다", requiredMode = REQUIRED))
        List<SalesStartGapResponse> gaps) {

    static StartSalesResponse from(StartSalesResult result) {
        return new StartSalesResponse(result.started(), EventStatusCode.from(result.status()),
                result.gaps().stream().map(SalesStartGapResponse::from).toList());
    }
}
