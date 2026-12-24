package com.ticketon.api.event;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.application.event.port.in.OpenAlertResult;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "한 행사의 오픈 알림 신청")
public record OpenAlertResponse(
        @Schema(description = "신청했는지", requiredMode = REQUIRED)
        boolean requested,

        @Schema(description = "알림 설정의 예매 오픈 알림이 켜져 있는지. false면 신청해도 메일과 문자가 가지 않으니 설정으로 안내한다", requiredMode = REQUIRED)
        boolean receiving) {

    static OpenAlertResponse from(OpenAlertResult result) {
        return new OpenAlertResponse(result.requested(), result.receiving());
    }
}
