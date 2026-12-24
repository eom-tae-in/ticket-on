package com.ticketon.application.account.service;

import com.ticketon.application.account.port.out.LoginAttemptRepository;
import com.ticketon.domain.account.LoginAttemptKey;
import java.time.Clock;
import java.time.Instant;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 로그인 시도 제한 — 관객 · 운영진 · 관리자 · 검표 계정 로그인이 함께 쓴다(docs/01 "로그인 시도 제한").
 * <p>
 * 로그인은 비밀번호를 보기 전에 {@link #begin}을, 비밀번호가 맞으면 {@link #succeed}를 부른다. 둘은 저마다 짧은 트랜잭션이다. 로그인이 예외로
 * 끝나도 실패가 남아야 하므로 <b>로그인 유스케이스는 이 둘을 트랜잭션으로 감싸지 않는다.</b> 비밀번호 해시를 비교하는 동안 DB 연결을 쥐지 않는
 * 까닭이기도 하다.
 */
@Component
public class LoginAttemptGuard {

    private final LoginAttemptRepository attemptRepository;
    private final Clock clock;

    LoginAttemptGuard(LoginAttemptRepository attemptRepository, Clock clock) {
        this.attemptRepository = attemptRepository;
        this.clock = clock;
    }

    /**
     * 시도를 시작한다 — 먼저 실패로 적는다.
     *
     * @throws com.ticketon.domain.error.RuleViolationException 막혀 있으면(LOGIN_TEMPORARILY_BLOCKED)
     */
    @Transactional
    public void begin(LoginAttemptKey key) {
        Instant now = clock.instant();
        attemptRepository.save(attemptRepository.lock(key, now).attempt(now));
    }

    /** 비밀번호가 맞았다 — 이어서 틀린 횟수를 지운다. */
    @Transactional
    public void succeed(LoginAttemptKey key) {
        attemptRepository.delete(key);
    }
}
