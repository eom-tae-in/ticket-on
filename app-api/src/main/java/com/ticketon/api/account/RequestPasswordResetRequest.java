package com.ticketon.api.account;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.NOT_REQUIRED;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.api.security.ReturnPath;
import com.ticketon.api.validation.FilledText;
import com.ticketon.application.account.port.in.RequestPasswordResetCommand;
import com.ticketon.domain.account.AccountKind;
import com.ticketon.domain.account.EmailAddress;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 비밀번호 찾기 요청 — 이메일 하나. 관객/주최자 중 어느 쪽인지는 경로로 고른다({@code /api/auth/audience/…}, {@code /api/auth/staff/…}).
 */
@Schema(description = "비밀번호 찾기 요청")
public record RequestPasswordResetRequest(
        @Schema(description = "이메일 — 고른 쪽 계정의 로그인 아이디. 대소문자는 가리지 않는다", example = "seoyun@example.com",
                requiredMode = REQUIRED)
        @FilledText(message = "이메일을 입력해 주세요.")
        @EmailAddressFormat
        String email,

        @Schema(description = "로그인한 뒤 돌아갈 화면 경로 — 같은 사이트 안의 경로('/'로 시작)만 메일의 링크에 싣는다", example = "/events/12/booking", requiredMode = NOT_REQUIRED)
        String returnPath) {

    RequestPasswordResetCommand toCommand(AccountKind accountKind) {
        return new RequestPasswordResetCommand(accountKind, EmailAddress.of(email), ReturnPath.sameSiteOf(returnPath));
    }
}
