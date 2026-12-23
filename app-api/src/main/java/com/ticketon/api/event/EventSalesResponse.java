package com.ticketon.api.event;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.NOT_REQUIRED;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.application.event.port.in.EventSalesResult;
import com.ticketon.common.KoreanTime;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.OffsetDateTime;

/**
 * 행사의 판매 상태.
 *
 * @param status       지금 행사 상태
 * @param pausable     [판매 중단]을 누를 수 있는지
 * @param resumeOption [재개] 버튼
 * @param pausedAt     주최자가 멈춘 시각
 * @param pauseReason  주최자가 적은 사유
 */
@Schema(description = "행사의 판매 상태")
public record EventSalesResponse(
        @Schema(description = "지금 시각을 반영한 행사 상태", requiredMode = REQUIRED)
        EventStatusCode status,

        @Schema(description = "[판매 중단]을 누를 수 있는지 — 판매 중일 때만", requiredMode = REQUIRED)
        boolean pausable,

        @Schema(description = "[재개] 버튼 — NOT_PAUSED면 숨기고, HELD_BY_ADMIN이면 \"관리자 조치로 중단됨\"을 보인다", requiredMode = REQUIRED)
        SalesResumeOptionCode resumeOption,

        @Schema(description = "주최자가 멈춘 시각(한국 시각). 주최자가 멈춘 상태가 아니면 null", example = "2026-10-15T10:00:00+09:00",
                requiredMode = NOT_REQUIRED, nullable = true)
        OffsetDateTime pausedAt,

        @Schema(description = "주최자가 적은 사유. 없으면 null", example = "좌석 배치를 다시 확인하고 있습니다", requiredMode = NOT_REQUIRED,
                nullable = true)
        String pauseReason) {

    static EventSalesResponse from(EventSalesResult result) {
        return new EventSalesResponse(EventStatusCode.from(result.status()), result.pausable(),
                SalesResumeOptionCode.from(result.resumeOption()),
                result.pausedAt() == null ? null : result.pausedAt().atZone(KoreanTime.ZONE).toOffsetDateTime(), result.pauseReason());
    }
}
