package com.ticketon.api.admin;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import io.swagger.v3.oas.annotations.media.Schema;

/** 등록한 주최자 정보 제공 요청. */
@Schema(description = "등록한 주최자 정보 제공 요청")
public record RegisterInformationRequestResponse(
        @Schema(description = "요청 id", requiredMode = REQUIRED)
        long requestId) {
}
