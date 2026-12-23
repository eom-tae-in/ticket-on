package com.ticketon.api.account;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.api.validation.FilledText;
import com.ticketon.application.account.port.in.ResendVerificationMailCommand;
import com.ticketon.domain.account.AccountKind;
import com.ticketon.domain.account.EmailAddress;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 인증 메일 다시 보내기 요청 — 이메일 하나. 관객/주최자 중 어느 쪽인지는 경로로 고른다({@code /api/auth/audience/…}, {@code /api/auth/staff/…}).
 */
@Schema(description = "인증 메일 다시 보내기 요청")
public record ResendVerificationMailRequest(
        @Schema(description = "가입할 때 적은 이메일. 대소문자는 가리지 않는다", example = "seoyun@example.com", requiredMode = REQUIRED)
        @FilledText(message = "이메일을 입력해 주세요.")
        @EmailAddressFormat
        String email) {

    ResendVerificationMailCommand toCommand(AccountKind accountKind) {
        return new ResendVerificationMailCommand(accountKind, EmailAddress.of(email));
    }
}
