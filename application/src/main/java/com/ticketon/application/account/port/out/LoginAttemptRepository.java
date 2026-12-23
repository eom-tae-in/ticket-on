package com.ticketon.application.account.port.out;

import com.ticketon.domain.account.AccountKind;
import com.ticketon.domain.account.EmailAddress;
import com.ticketon.domain.account.LoginAttemptKey;
import com.ticketon.domain.account.LoginAttempts;
import java.time.Instant;

/**
 * 로그인 시도 기록 저장소 — 나가는 포트(docs/01 "로그인 시도 제한"). 이메일은 대소문자를 가리지 않고, 적은 그대로 남기지 않는다.
 */
public interface LoginAttemptRepository {

    /**
     * 그 계정과 접속 주소의 기록을 이 트랜잭션이 끝날 때까지 잠그고 읽는다. 없으면 실패 0번인 기록을 만든다. 같은 계정에 같은 주소로 한꺼번에 온
     * 요청은 여기서 차례를 기다려, 횟수가 빠짐없이 세어진다.
     */
    LoginAttempts lock(LoginAttemptKey key, Instant now);

    /** 잠근 기록을 새 값으로 바꾼다. */
    void save(LoginAttempts attempts);

    /** 그 계정과 접속 주소의 기록을 지운다 — 로그인에 성공했을 때. */
    void delete(LoginAttemptKey key);

    /** 모든 접속 주소에서 그 계정의 기록을 지운다 — 비밀번호를 재설정했을 때. */
    void deleteAllOf(AccountKind accountKind, EmailAddress email);

    /**
     * 마지막 시도가 그 일시보다 앞선 기록을 지운다.
     *
     * @return 지운 기록 수
     */
    int deleteAttemptedBefore(Instant instant);
}
