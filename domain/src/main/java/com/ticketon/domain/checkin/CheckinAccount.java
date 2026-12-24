package com.ticketon.domain.checkin;

import com.ticketon.domain.account.PasswordHash;
import java.util.Objects;
import java.util.OptionalLong;

/**
 * 검표 계정 — 사람이 아니라 입구에 놓인 태블릿의 계정(docs/01 "검표 계정"). 행사마다 하나이고 여러 기기가 함께 로그인한다. 이메일도 개인정보도 없어
 * 비밀번호를 잊으면 운영진이 재발급한다. 어느 입구인지는 계정이 아니라 기기가 고른다.
 */
public final class CheckinAccount {

    /** 새 비밀번호의 자릿수 — 숫자만 써서 태블릿에서 옮겨 적기 쉽다. 이어서 틀리면 막히므로(docs/01 "로그인 시도 제한") 숫자로도 맞히기 어렵다. */
    public static final int PASSWORD_DIGIT_COUNT = 10;

    private final Long id;
    private final long eventId;
    private final CheckinLoginId loginId;
    private PasswordHash passwordHash;

    private CheckinAccount(Long id, long eventId, CheckinLoginId loginId, PasswordHash passwordHash) {
        if (eventId < 1) {
            throw new IllegalArgumentException("행사 id는 1 이상이어야 합니다: " + eventId);
        }
        this.id = id;
        this.eventId = eventId;
        this.loginId = Objects.requireNonNull(loginId, "loginId");
        this.passwordHash = Objects.requireNonNull(passwordHash, "passwordHash");
    }

    public static CheckinAccount issue(long eventId, CheckinLoginId loginId, PasswordHash passwordHash) {
        return new CheckinAccount(null, eventId, loginId, passwordHash);
    }

    public static CheckinAccount restore(long id, long eventId, CheckinLoginId loginId, PasswordHash passwordHash) {
        return new CheckinAccount(id, eventId, loginId, passwordHash);
    }

    /** 비밀번호를 바꾼다. 아이디는 그대로다. 로그인된 기기를 끊는 일은 서비스가 한다. */
    public void reissuePassword(PasswordHash newPasswordHash) {
        passwordHash = Objects.requireNonNull(newPasswordHash, "newPasswordHash");
    }

    public OptionalLong id() {
        return id == null ? OptionalLong.empty() : OptionalLong.of(id);
    }

    public long eventId() {
        return eventId;
    }

    public CheckinLoginId loginId() {
        return loginId;
    }

    public PasswordHash passwordHash() {
        return passwordHash;
    }
}
