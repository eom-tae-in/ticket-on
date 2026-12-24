package com.ticketon.api.eventchange;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import io.swagger.v3.oas.annotations.media.Schema;

/** 새 배치도를 그릴 초안. */
@Schema(description = "새 배치도를 그릴 초안")
public record FloorPlanDraftResponse(
        @Schema(description = "초안 행사 id — 행사 만들기의 배치도 API로 고친다", example = "77", requiredMode = REQUIRED)
        long draftEventId) {
}
