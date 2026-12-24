package com.ticketon.api.eventchange;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import java.time.OffsetDateTime;

/** 공연 지연 처리 요청. */
@Schema(description = "공연 지연 처리")
public record HandlePerformanceDelayRequest(
        @Schema(description = "실제로 시작한 시각", example = "2027-03-19T20:15:00+09:00", requiredMode = REQUIRED)
        @NotNull(message = "실제 시작 시각을 입력해 주세요.")
        OffsetDateTime actualStart) {
}
