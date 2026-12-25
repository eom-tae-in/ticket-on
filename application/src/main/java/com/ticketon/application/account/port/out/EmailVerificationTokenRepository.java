package com.ticketon.application.account.port.out;

import com.ticketon.domain.account.EmailVerificationToken;
import java.time.Instant;
import java.util.Optional;

/**
 * 이메일 인증 링크 저장소 — 나가는 포트. 인증한 뒤에도 링크를 지우지 않는다({@link EmailVerificationToken}).
 * 대체되지 않은 링크는 계정마다 하나다. 새 링크를 저장하기 전에 {@link #replaceTokensOf}로 앞의 링크를 대체한다.
 */
public interface EmailVerificationTokenRepository {

    void add(EmailVerificationToken token);

    /**
     * 그 계정의 대체되지 않은 링크를 모두 대체된 링크로 바꾼다. 같은 트랜잭션에서 계정을 잠근 뒤, 새 링크를 {@link #add}하기 바로 전에 부른다.
     *
     * @param replacedAt 새 링크를 보내는 일시
     */
    void replaceTokensOf(long audienceAccountId, Instant replacedAt);

    /** 링크에 담긴 값으로 찾는다. 발급한 적 없는 값이면 비어 있다. */
    Optional<EmailVerificationToken> findByValue(String value);

    /**
     * 그 계정에 이 일시보다 뒤에 만든 링크가 있는지. 같은 메일을 되풀이해 보내지 않으려고 본다(TimePolicy.ACCOUNT_LINK_MAIL_INTERVAL).
     * 계정을 잠근 뒤에 부른다.
     */
    boolean existsIssuedAfter(long audienceAccountId, Instant instant);
}
