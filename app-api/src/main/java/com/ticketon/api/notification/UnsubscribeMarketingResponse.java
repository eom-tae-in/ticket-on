package com.ticketon.api.notification;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;

/** 마케팅 수신 거부 결과. */
@Schema(description = "마케팅 수신 거부 결과")
public record UnsubscribeMarketingResponse(
        @Schema(description = "철회한 날(한국 날짜)", requiredMode = REQUIRED)
        LocalDate withdrawnOn) {
}
