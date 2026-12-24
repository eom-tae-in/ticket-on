package com.ticketon.api.eventchange;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.application.eventchange.port.in.DelayRefundResult;
import io.swagger.v3.oas.annotations.media.Schema;

/** 공연 지연을 처리한 결과({@link DelayRefundResult}). 결제 업체의 환불과 알림은 이어서 나간다. */
@Schema(description = "공연 지연을 처리한 결과")
public record DelayRefundResponse(
        @Schema(description = "환급한 티켓 장수", example = "88", requiredMode = REQUIRED)
        int tickets,
        @Schema(description = "환급 합계(원)", example = "316000", requiredMode = REQUIRED)
        long refundAmount) {

    static DelayRefundResponse from(DelayRefundResult result) {
        return new DelayRefundResponse(result.tickets(), result.refundAmount());
    }
}
