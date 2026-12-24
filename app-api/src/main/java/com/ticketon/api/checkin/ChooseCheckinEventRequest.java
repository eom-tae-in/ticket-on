package com.ticketon.api.checkin;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

@Schema(description = "검표할 행사 고르기 요청")
public record ChooseCheckinEventRequest(
        @Schema(description = "행사를 여는 주최자 id", example = "3", requiredMode = REQUIRED)
        @NotNull(message = "주최자를 골라 주세요.") @Positive(message = "형식이 올바르지 않습니다.")
        Long organizerId,

        @Schema(description = "행사 id", example = "41", requiredMode = REQUIRED)
        @NotNull(message = "행사를 골라 주세요.") @Positive(message = "형식이 올바르지 않습니다.")
        Long eventId) {
}
