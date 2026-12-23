package com.ticketon.api.booking;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

/**
 * 수량형 매수 정하기 요청.
 *
 * @param zoneId 수량형 구역
 * @param count  매수
 */
@Schema(description = "수량형 매수 정하기")
public record ChooseTicketQuantityRequest(
        @Schema(description = "수량형 구역 id", example = "31", requiredMode = REQUIRED)
        @NotNull(message = "구역을 선택해 주세요.")
        @Positive(message = "형식이 올바르지 않습니다.")
        Long zoneId,

        @Schema(description = "매수 — 묶음권이면 장수. 0이면 모두 놓는다", example = "2", requiredMode = REQUIRED)
        @NotNull(message = "매수를 선택해 주세요.")
        @PositiveOrZero(message = "매수는 0 이상이어야 합니다.")
        Integer count) {
}
