package com.ticketon.api.admin;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import io.swagger.v3.oas.annotations.media.Schema;

/** 등록한 대신 취소 문의. */
@Schema(description = "등록한 대신 취소 문의")
public record RegisterCancellationInquiryResponse(
        @Schema(description = "문의 id", requiredMode = REQUIRED)
        long inquiryId) {
}
