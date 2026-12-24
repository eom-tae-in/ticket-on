package com.ticketon.api.eventchange;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import io.swagger.v3.oas.annotations.media.Schema;

/** 신청한 결과 — 관리자가 승인해야 바뀐다. */
@Schema(description = "신청한 결과")
public record EventChangeRequestedResponse(
        @Schema(description = "신청 id", example = "7", requiredMode = REQUIRED)
        long requestId) {
}
