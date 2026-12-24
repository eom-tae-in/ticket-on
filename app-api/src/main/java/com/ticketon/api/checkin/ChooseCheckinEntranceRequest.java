package com.ticketon.api.checkin;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

@Schema(description = "입구 고르기 요청")
public record ChooseCheckinEntranceRequest(
        @Schema(description = "입구 id", example = "12", requiredMode = REQUIRED)
        @NotNull(message = "입구를 골라 주세요.") @Positive(message = "형식이 올바르지 않습니다.")
        Long entranceId) {
}
