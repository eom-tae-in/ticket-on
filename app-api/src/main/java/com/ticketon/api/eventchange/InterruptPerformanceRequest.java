package com.ticketon.api.eventchange;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.NOT_REQUIRED;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.application.eventchange.port.in.ConfirmedCancellation;
import com.ticketon.domain.eventchange.ForceMajeureExplanation;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import java.time.OffsetDateTime;

/**
 * 공연 중단 처리 요청.
 *
 * @param stoppedAt   멈춘 시각
 * @param cause       사유
 * @param explanation 불가항력의 까닭
 */
@Schema(description = "공연 중단 처리")
public record InterruptPerformanceRequest(
        @Schema(description = "멈춘 시각", example = "2027-03-19T20:10:00+09:00", requiredMode = REQUIRED)
        @NotNull(message = "멈춘 시각을 입력해 주세요.")
        OffsetDateTime stoppedAt,

        @Schema(description = "사유 — ORGANIZER_CIRCUMSTANCES(주최자 사정), FORCE_MAJEURE(불가항력)", requiredMode = REQUIRED)
        @NotNull(message = "사유를 골라 주세요.")
        CancellationCauseCode cause,

        @Schema(description = "불가항력이면 어떤 일이 있었는지 — 200자까지. 주최자 사정이면 비운다", example = "태풍 경보로 서울시가 야외 행사 중지를 요청했습니다.",
                requiredMode = NOT_REQUIRED, nullable = true)
        @ForceMajeureExplanationRule
        String explanation) {

    ConfirmedCancellation toCancellation() {
        return new ConfirmedCancellation(cause.toCause(), ForceMajeureExplanation.fromInput(explanation));
    }
}
