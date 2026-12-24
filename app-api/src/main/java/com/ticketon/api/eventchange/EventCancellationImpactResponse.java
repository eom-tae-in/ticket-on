package com.ticketon.api.eventchange;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.application.eventchange.port.in.EventCancellationImpactResult;
import io.swagger.v3.oas.annotations.media.Schema;

/** 행사 취소의 확인 화면({@link EventCancellationImpactResult}). */
@Schema(description = "행사 취소의 확인 화면")
public record EventCancellationImpactResponse(
        @Schema(description = "확인하려고 입력할 행사명", example = "새벽의 끝", requiredMode = REQUIRED)
        String eventTitle,

        @Schema(description = "취소할 회차 수 — 아직 시작하지 않은 회차", example = "3", requiredMode = REQUIRED)
        int cancelledSessions,

        @Schema(description = "그대로 정산하는 회차 수", example = "6", requiredMode = REQUIRED)
        int performedSessions,

        @Schema(description = "돌려줄 것", requiredMode = REQUIRED)
        CancellationImpactResponse impact,

        @Schema(description = "취소한 뒤 행사가 어떻게 되는지", requiredMode = REQUIRED)
        CancellationOutcomeCode outcome) {

    static EventCancellationImpactResponse from(EventCancellationImpactResult result) {
        return new EventCancellationImpactResponse(result.eventTitle(), result.cancelledSessions(), result.performedSessions(),
                CancellationImpactResponse.from(result.impact()), CancellationOutcomeCode.from(result.outcome()));
    }
}
