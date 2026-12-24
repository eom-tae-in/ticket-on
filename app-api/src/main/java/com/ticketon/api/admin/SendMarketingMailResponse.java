package com.ticketon.api.admin;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import io.swagger.v3.oas.annotations.media.Schema;

/** 보내기로 한 광고 메일. */
@Schema(description = "보내기로 한 광고 메일")
public record SendMarketingMailResponse(
        @Schema(description = "받을 사람 수", example = "1284", requiredMode = REQUIRED)
        int recipients) {
}
