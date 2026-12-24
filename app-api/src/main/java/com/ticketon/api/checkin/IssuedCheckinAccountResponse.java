package com.ticketon.api.checkin;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.application.checkin.port.in.IssuedCheckinAccountResult;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "방금 만들었거나 재발급한 검표 계정 — 비밀번호는 이때만 보인다")
public record IssuedCheckinAccountResponse(
        @Schema(description = "검표 아이디", example = "gate-482913", requiredMode = REQUIRED)
        String loginId,

        @Schema(description = "비밀번호", example = "4827193055", requiredMode = REQUIRED)
        String password) {

    static IssuedCheckinAccountResponse from(IssuedCheckinAccountResult result) {
        return new IssuedCheckinAccountResponse(result.loginId(), result.password());
    }

    @Override
    public String toString() {
        return "IssuedCheckinAccountResponse[loginId=" + loginId + ", password=****]";
    }
}
