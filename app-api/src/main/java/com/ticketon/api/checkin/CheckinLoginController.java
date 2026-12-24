package com.ticketon.api.checkin;

import com.ticketon.api.security.SessionLogin;
import com.ticketon.application.checkin.port.in.LogInCheckinUseCase;
import com.ticketon.domain.account.AccountRef;
import com.ticketon.domain.account.ClientAddress;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth/checkin")
@Tag(name = "검표 로그인", description = "검표 계정 로그인 · 로그아웃 (docs/01 \"검표 계정\")")
public class CheckinLoginController {

    private final LogInCheckinUseCase logInCheckinUseCase;
    private final SessionLogin sessionLogin;

    public CheckinLoginController(LogInCheckinUseCase logInCheckinUseCase, SessionLogin sessionLogin) {
        this.logInCheckinUseCase = logInCheckinUseCase;
        this.sessionLogin = sessionLogin;
    }

    @Operation(summary = "로그인", description = "여러 기기가 같은 계정으로 함께 로그인한다. 없는 아이디와 틀린 비밀번호는 409 CHECKIN_LOGIN_FAILED 하나다. "
            + "여러 번 틀리면 잠시 409 LOGIN_TEMPORARILY_BLOCKED, 마지막 회차가 끝났으면 409 CHECKIN_CLOSED.")
    @PostMapping("/login")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logIn(@Valid @RequestBody LogInCheckinRequest request, HttpServletRequest httpRequest, HttpServletResponse httpResponse) {
        AccountRef account = logInCheckinUseCase.logIn(request.toCommand(ClientAddress.of(httpRequest.getRemoteAddr())));
        CheckinDeviceSession.forget(httpRequest);
        sessionLogin.logIn(account, httpRequest, httpResponse);
    }

    @Operation(summary = "로그아웃", description = "이 기기만 끊는다. 로그인하지 않았어도 204다.")
    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logOut(HttpServletRequest httpRequest, HttpServletResponse httpResponse) {
        sessionLogin.logOut(httpRequest, httpResponse);
    }
}
