package com.ticketon.api.account;

import com.ticketon.api.config.DetachedExecution;
import com.ticketon.application.account.port.in.ResendVerificationMailCommand;
import com.ticketon.application.account.port.in.ResendVerificationMailUseCase;
import com.ticketon.domain.account.AccountKind;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * 인증 메일 다시 보내기 — 로그인 없이 여는 /api/auth 아래에 둔다(api/security). 관객/주최자 중 어느 쪽인지는 경로로 고른다.
 * <p>
 * 비밀번호 찾기({@link PasswordResetController})처럼 <b>가입 여부와 상관없이 같은 응답</b>이고, 걸리는 시간으로도 드러나지 않게 유스케이스를
 * 응답과 떼어 부른다({@link DetachedExecution}).
 */
@RestController
@RequestMapping("/api/auth")
@Tag(name = "인증 메일 다시 보내기", description = "가입 인증 메일을 다시 받는다 — 가입 여부와 상관없이 같은 안내 (docs/01 \"인증 메일을 못 받았을 때\")")
public class VerificationMailController {

    private static final String SAME_ANSWER = "가입 여부·계정 상태와 상관없이 언제나 본문 없는 202다. 그 이메일의 가입이 인증을 기다리고 있을 때만 메일이 가고, "
            + "앞에 보낸 링크는 쓸 수 없게 된다(열면 409 EMAIL_VERIFICATION_LINK_REPLACED). ";

    private final ResendVerificationMailUseCase resendVerificationMailUseCase;
    private final DetachedExecution detachedExecution;

    public VerificationMailController(ResendVerificationMailUseCase resendVerificationMailUseCase,
            DetachedExecution detachedExecution) {
        this.resendVerificationMailUseCase = resendVerificationMailUseCase;
        this.detachedExecution = detachedExecution;
    }

    @Operation(summary = "관객 인증 메일 다시 보내기", description = SAME_ANSWER + "관객 가입만 본다.")
    @PostMapping("/audience/email-verification-mail")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void resendAudienceVerificationMail(@Valid @RequestBody ResendVerificationMailRequest request) {
        resendDetached(request.toCommand(AccountKind.AUDIENCE));
    }

    @Operation(summary = "주최자 인증 메일 다시 보내기", description = SAME_ANSWER + "운영진 로그인 가입만 본다. 메일 제목에 [주최]가 붙는다.")
    @PostMapping("/staff/email-verification-mail")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void resendStaffVerificationMail(@Valid @RequestBody ResendVerificationMailRequest request) {
        resendDetached(request.toCommand(AccountKind.STAFF));
    }

    /** 로그에 남을 일 이름에는 이메일을 넣지 않는다. */
    private void resendDetached(ResendVerificationMailCommand command) {
        detachedExecution.run("인증 메일 다시 보내기 — " + command.accountKind(),
                () -> resendVerificationMailUseCase.resend(command));
    }
}
