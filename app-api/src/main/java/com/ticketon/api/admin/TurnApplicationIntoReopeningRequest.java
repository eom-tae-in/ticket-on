package com.ticketon.api.admin;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/** 새 주최자 신청을 다시 열기로 돌리는 요청. */
@Schema(description = "다시 열기로 돌리기 요청")
public record TurnApplicationIntoReopeningRequest(
        @Schema(description = "다시 열 닫힌 주최자 id — 심사 화면의 similarClosedOrganizers에서 고른다", example = "8", requiredMode = REQUIRED)
        @NotNull(message = "다시 열 주최자를 골라 주세요.")
        @Positive(message = "형식이 올바르지 않습니다.")
        Long closedOrganizerId) {
}
