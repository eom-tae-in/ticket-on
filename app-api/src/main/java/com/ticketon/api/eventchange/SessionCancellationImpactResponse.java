package com.ticketon.api.eventchange;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.NOT_REQUIRED;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.ticketon.application.eventchange.port.in.SessionCancellationImpactResult;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.time.LocalTime;

/** 회차 취소의 비교 화면({@link SessionCancellationImpactResult}). */
@Schema(description = "회차 취소의 비교 화면")
public record SessionCancellationImpactResponse(
        @Schema(description = "확인하려고 입력할 행사명", example = "새벽의 끝", requiredMode = REQUIRED)
        String eventTitle,

        @Schema(description = "회차 날짜", example = "2027-03-15", requiredMode = REQUIRED)
        LocalDate date,

        @Schema(description = "회차 시작 시각. 종일형이면 없다", example = "19:30", type = "string", requiredMode = NOT_REQUIRED, nullable = true)
        @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "HH:mm")
        LocalTime startTime,

        @Schema(description = "돌려줄 것", requiredMode = REQUIRED)
        CancellationImpactResponse impact,

        @Schema(description = "지금 살 수 있는 다른 회차에 남은 자리 합계", example = "27", requiredMode = REQUIRED)
        int remainingElsewhere,

        @Schema(description = "이 회차의 티켓 장수만큼 다른 회차에 자리가 남았는지", requiredMode = REQUIRED)
        boolean everyoneCanMove,

        @Schema(description = "취소한 뒤 행사가 어떻게 되는지", requiredMode = REQUIRED)
        CancellationOutcomeCode outcome) {

    static SessionCancellationImpactResponse from(SessionCancellationImpactResult result) {
        return new SessionCancellationImpactResponse(result.eventTitle(), result.date(), result.startTime(),
                CancellationImpactResponse.from(result.impact()), result.remainingElsewhere(), result.everyoneCanMove(),
                CancellationOutcomeCode.from(result.outcome()));
    }
}
