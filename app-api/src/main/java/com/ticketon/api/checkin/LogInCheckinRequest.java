package com.ticketon.api.checkin;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.api.validation.FilledText;
import com.ticketon.application.checkin.port.in.LogInCheckinCommand;
import com.ticketon.domain.account.ClientAddress;
import com.ticketon.domain.account.EnteredPassword;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;

@Schema(description = "검표 로그인 요청")
public record LogInCheckinRequest(
        @Schema(description = "검표 아이디. 대소문자는 가리지 않는다", example = "gate-482913", requiredMode = REQUIRED)
        @FilledText(message = "검표 아이디를 입력해 주세요.")
        String loginId,

        @Schema(description = "비밀번호", requiredMode = REQUIRED)
        @NotEmpty(message = "비밀번호를 입력해 주세요.")
        String password) {

    LogInCheckinCommand toCommand(ClientAddress clientAddress) {
        return new LogInCheckinCommand(loginId, new EnteredPassword(password), clientAddress);
    }

    @Override
    public String toString() {
        return "LogInCheckinRequest[loginId=" + loginId + ", password=****]";
    }
}
