package com.ticketon.application.checkin.port.in;

import java.util.Objects;

/**
 * 방금 만들었거나 재발급한 검표 계정. 비밀번호 원문은 이때 한 번만 나간다.
 */
public record IssuedCheckinAccountResult(String loginId, String password) {

    public IssuedCheckinAccountResult {
        Objects.requireNonNull(loginId, "loginId");
        Objects.requireNonNull(password, "password");
    }

    @Override
    public String toString() {
        return "IssuedCheckinAccountResult[loginId=" + loginId + ", password=****]";
    }
}
