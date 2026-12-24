package com.ticketon.api.eventchange;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.NOT_REQUIRED;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.ticketon.application.eventchange.port.in.InterruptionImpactResult;
import com.ticketon.common.KoreanTime;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;

/** 공연 중단 처리 화면({@link InterruptionImpactResult}). */
@Schema(description = "공연 중단 처리 화면")
public record InterruptionImpactResponse(
        @Schema(description = "회차 날짜", example = "2027-03-15", requiredMode = REQUIRED)
        LocalDate date,

        @Schema(description = "회차 시작 시각. 종일형이면 없다", example = "19:30", type = "string", requiredMode = NOT_REQUIRED, nullable = true)
        @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "HH:mm")
        LocalTime startTime,

        @Schema(description = "시작한 시각 — 공연 지연을 처리한 회차면 실제 시작 시각", requiredMode = REQUIRED)
        OffsetDateTime startedAt,

        @Schema(description = "예정 종료 시각", requiredMode = REQUIRED)
        OffsetDateTime endsAt,

        @Schema(description = "이때까지 멈췄으면 처리한다 — 예정 시간의 절반", requiredMode = REQUIRED)
        OffsetDateTime refundableUntil,

        @Schema(description = "돌려줄 것", requiredMode = REQUIRED)
        CancellationImpactResponse impact) {

    static InterruptionImpactResponse from(InterruptionImpactResult result) {
        return new InterruptionImpactResponse(result.date(), result.startTime(), korean(result.startedAt()), korean(result.endsAt()),
                korean(result.refundableUntil()), CancellationImpactResponse.from(result.impact()));
    }

    private static OffsetDateTime korean(Instant instant) {
        return instant.atZone(KoreanTime.ZONE).toOffsetDateTime();
    }
}
