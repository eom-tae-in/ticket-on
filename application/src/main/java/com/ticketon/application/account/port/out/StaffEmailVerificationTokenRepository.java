package com.ticketon.application.account.port.out;

import com.ticketon.domain.account.StaffEmailVerificationToken;
import java.time.Instant;
import java.util.Optional;

/**
 * 운영진 로그인 이메일 인증 링크 저장소 — 나가는 포트. 인증한 뒤에도 링크를 지우지 않는다({@link StaffEmailVerificationToken}).
 * 관객 인증 링크({@link EmailVerificationTokenRepository})와 따로 둔다 — 한쪽 링크로 다른 쪽 계정을 인증할 수 없다.
 */
public interface StaffEmailVerificationTokenRepository {

    void add(StaffEmailVerificationToken token);

    /**
     * 그 계정의 대체되지 않은 링크를 모두 대체된 링크로 바꾼다. 같은 트랜잭션에서 계정을 잠근 뒤, 새 링크를 {@link #add}하기 바로 전에 부른다.
     *
     * @param replacedAt 새 링크를 보내는 일시
     */
    void replaceTokensOf(long staffAccountId, Instant replacedAt);

    /** 링크에 담긴 값으로 찾는다. 발급한 적 없는 값이면 비어 있다. */
    Optional<StaffEmailVerificationToken> findByValue(String value);

    /**
     * 그 계정의 인증 링크를 모두 지운다 — 운영진 로그인을 탈퇴할 때(회원 탈퇴 시 법정 보존 대상 외 즉시 파기, docs/11 "데이터 보관").
     * 지운 링크를 다시 열면 발급한 적 없는 링크처럼 안내된다.
     *
     * @return 지운 링크 수
     */
    int deleteAllOf(long staffAccountId);

    /**
     * 그 계정에 이 일시보다 뒤에 만든 링크가 있는지. 같은 메일을 되풀이해 보내지 않으려고 본다(TimePolicy.ACCOUNT_LINK_MAIL_INTERVAL).
     * 계정을 잠근 뒤에 부른다.
     */
    boolean existsIssuedAfter(long staffAccountId, Instant instant);
}
