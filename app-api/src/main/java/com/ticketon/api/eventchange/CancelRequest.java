package com.ticketon.api.eventchange;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.NOT_REQUIRED;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.application.eventchange.port.in.ConfirmedCancellation;
import com.ticketon.domain.eventchange.ForceMajeureExplanation;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

/**
 * 회차 취소 · 행사 취소 요청.
 *
 * @param cause       사유
 * @param explanation 불가항력의 까닭
 * @param eventTitle  확인하려고 입력한 행사명
 */
@Schema(description = "회차 취소 · 행사 취소")
public record CancelRequest(
        @Schema(description = "사유 — ORGANIZER_CIRCUMSTANCES(주최자 사정), FORCE_MAJEURE(불가항력)", requiredMode = REQUIRED)
        @NotNull(message = "사유를 골라 주세요.")
        CancellationCauseCode cause,

        @Schema(description = "불가항력이면 어떤 일이 있었는지 — 200자까지. 주최자 사정이면 비운다", example = "태풍 경보로 서울시가 야외 행사 중지를 요청했습니다.",
                requiredMode = NOT_REQUIRED, nullable = true)
        @ForceMajeureExplanationRule
        String explanation,

        @Schema(description = "확인하려고 그대로 입력한 행사명", example = "새벽의 끝", requiredMode = REQUIRED)
        @NotNull(message = "행사명을 입력해 주세요.")
        String eventTitle) {

    ConfirmedCancellation toCancellation() {
        return new ConfirmedCancellation(cause.toCause(), ForceMajeureExplanation.fromInput(explanation));
    }
}
