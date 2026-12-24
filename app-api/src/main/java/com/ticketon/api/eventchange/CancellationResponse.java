package com.ticketon.api.eventchange;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.api.event.EventStatusCode;
import com.ticketon.application.eventchange.port.in.CancellationResult;
import io.swagger.v3.oas.annotations.media.Schema;

/** 취소한 결과({@link CancellationResult}). 결제 업체의 환불과 알림은 이어서 나간다. */
@Schema(description = "취소한 결과")
public record CancellationResponse(
        @Schema(description = "그 뒤의 행사 상태", requiredMode = REQUIRED)
        EventStatusCode eventStatus,

        @Schema(description = "환불한 예매 티켓 장수", example = "89", requiredMode = REQUIRED)
        int tickets,

        @Schema(description = "환불 합계(원)", example = "3160000", requiredMode = REQUIRED)
        long refundAmount,

        @Schema(description = "배상 합계(원)", example = "316000", requiredMode = REQUIRED)
        long compensation,

        @Schema(description = "배상을 관리자 확인까지 보류했는지", requiredMode = REQUIRED)
        boolean compensationHeld) {

    static CancellationResponse from(CancellationResult result) {
        return new CancellationResponse(EventStatusCode.from(result.eventStatus()), result.tickets(), result.refundAmount(),
                result.compensation(), result.compensationHeld());
    }
}
