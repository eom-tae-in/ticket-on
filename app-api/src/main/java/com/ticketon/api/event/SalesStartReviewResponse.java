package com.ticketon.api.event;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.application.pricing.port.in.SalesStartGapResult;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * 판매 시작 전 검토.
 *
 * @param gaps 빠진 것. 비어 있으면 시작할 수 있다
 */
@Schema(description = "판매 시작 전 검토")
public record SalesStartReviewResponse(
        @ArraySchema(arraySchema = @Schema(description = "빠진 것, 위저드 단계 순서. 비어 있으면 판매를 시작할 수 있다", requiredMode = REQUIRED))
        List<SalesStartGapResponse> gaps) {

    static SalesStartReviewResponse from(List<SalesStartGapResult> gaps) {
        return new SalesStartReviewResponse(gaps.stream().map(SalesStartGapResponse::from).toList());
    }
}
