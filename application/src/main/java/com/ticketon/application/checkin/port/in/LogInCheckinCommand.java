package com.ticketon.application.checkin.port.in;

import com.ticketon.domain.account.ClientAddress;
import com.ticketon.domain.account.EnteredPassword;
import java.util.Objects;

/**
 * 검표 계정 로그인 입력.
 *
 * @param loginId 적은 검표 아이디 그대로 — 꼴이 틀려도 "아이디 또는 비밀번호가 틀렸다"로 답한다
 */
public record LogInCheckinCommand(String loginId, EnteredPassword password, ClientAddress clientAddress) {

    public LogInCheckinCommand {
        Objects.requireNonNull(loginId, "loginId");
        Objects.requireNonNull(password, "password");
        Objects.requireNonNull(clientAddress, "clientAddress");
    }
}
