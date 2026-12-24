package com.ticketon.api.account;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.NOT_REQUIRED;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.api.security.ReturnPath;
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
        String email,

        @Schema(description = "로그인한 뒤 돌아갈 화면 경로 — 같은 사이트 안의 경로('/'로 시작)만 메일의 링크에 싣는다", example = "/events/12/booking", requiredMode = NOT_REQUIRED)
        String returnPath) {

    ResendVerificationMailCommand toCommand(AccountKind accountKind) {
        return new ResendVerificationMailCommand(accountKind, EmailAddress.of(email), ReturnPath.sameSiteOf(returnPath));
    }
}
