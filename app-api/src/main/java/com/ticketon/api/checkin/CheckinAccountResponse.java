package com.ticketon.api.checkin;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.NOT_REQUIRED;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.application.checkin.port.in.CheckinAccountResult;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "행사의 검표 계정")
public record CheckinAccountResponse(
        @Schema(description = "검표 아이디. 아직 만들지 않았으면 없다", example = "gate-482913", requiredMode = NOT_REQUIRED)
        String loginId,

        @Schema(description = "오늘 회차가 있는지 — 재발급하기 전에 경고한다", requiredMode = REQUIRED)
        boolean sessionToday) {

    static CheckinAccountResponse from(CheckinAccountResult result) {
        return new CheckinAccountResponse(result.loginId(), result.sessionToday());
    }
}
