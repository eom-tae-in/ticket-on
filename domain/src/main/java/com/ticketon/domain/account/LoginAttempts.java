package com.ticketon.domain.account;

import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.policy.QuantityPolicy;
import com.ticketon.domain.policy.TimePolicy;
import java.time.Instant;
import java.util.Objects;

/**
 * 한 계정에 한 접속 주소로 이어서 실패한 로그인(docs/01 "로그인 시도 제한").
 * <p>
 * 이어서 {@link QuantityPolicy#LOGIN_FAILURE_LIMIT}번 실패하면 마지막 실패부터 {@link TimePolicy#LOGIN_BLOCK_DURATION} 동안 막는다. 막힌
 * 동안의 시도는 세지 않아 막히는 시간이 늘어나지 않는다. 풀린 뒤에는 처음부터 다시 센다.
 * <p>
 * <b>비밀번호를 보기 전에 먼저 실패로 적고({@link #attempt}), 맞으면 기록을 지운다.</b> 본 뒤에 적으면 여러 요청을 한꺼번에 보내 제한보다 많이
 * 넣어 볼 수 있다.
 *
 * @param key             계정과 접속 주소
 * @param failureCount    이어서 실패한 횟수. 시도한 적 없으면 0
 * @param lastAttemptedAt 마지막으로 시도한 일시
 */
public record LoginAttempts(LoginAttemptKey key, int failureCount, Instant lastAttemptedAt) {

    public LoginAttempts {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(lastAttemptedAt, "lastAttemptedAt");
        if (failureCount < 0) {
            throw new IllegalArgumentException("실패 횟수는 0 이상이어야 합니다: " + failureCount);
        }
    }

    /**
     * 지금 한 번 시도한다 — 실패로 적은 새 기록을 돌려준다.
     *
     * @throws RuleViolationException 막혀 있으면({@link AccountErrorCode#LOGIN_TEMPORARILY_BLOCKED})
     */
    public LoginAttempts attempt(Instant now) {
        Objects.requireNonNull(now, "now");
        if (failureCount < QuantityPolicy.LOGIN_FAILURE_LIMIT) {
            return new LoginAttempts(key, failureCount + 1, now);
        }
        Instant blockedUntil = lastAttemptedAt.plus(TimePolicy.LOGIN_BLOCK_DURATION);
        if (now.isBefore(blockedUntil)) {
            throw new RuleViolationException(AccountErrorCode.LOGIN_TEMPORARILY_BLOCKED,
                    key.accountKind() + " 로그인, 풀리는 일시 " + blockedUntil);
        }
        return new LoginAttempts(key, 1, now);
    }
}
