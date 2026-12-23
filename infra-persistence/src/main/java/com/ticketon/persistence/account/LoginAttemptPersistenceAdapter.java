package com.ticketon.persistence.account;

import static com.ticketon.persistence.jooq.Tables.LOGIN_ATTEMPT;

import com.ticketon.application.account.port.out.LoginAttemptRepository;
import com.ticketon.domain.account.AccountKind;
import com.ticketon.domain.account.EmailAddress;
import com.ticketon.domain.account.LoginAttemptKey;
import com.ticketon.domain.account.LoginAttempts;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.HexFormat;
import java.util.Locale;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.springframework.stereotype.Component;

/**
 * 로그인 시도 기록 저장소(login_attempt — V32) 어댑터.
 * <p>
 * 이메일은 소문자로 바꾼 값의 SHA-256만 저장한다 — 가입하지 않은 사람의 이메일이 적힐 수 있다.
 */
@Component
public class LoginAttemptPersistenceAdapter implements LoginAttemptRepository {

    private final DSLContext dsl;

    public LoginAttemptPersistenceAdapter(DSLContext dsl) {
        this.dsl = dsl;
    }

    /**
     * 없으면 넣고, 있으면 같은 값으로 고친다. 한 문장으로 줄을 잠그고 읽어, 넣기와 읽기 사이에 다른 요청이 줄을 지워도 빈손이 되지 않는다.
     */
    @Override
    public LoginAttempts lock(LoginAttemptKey key, Instant now) {
        return dsl.insertInto(LOGIN_ATTEMPT)
                .set(LOGIN_ATTEMPT.ACCOUNT_KIND, key.accountKind().name())
                .set(LOGIN_ATTEMPT.EMAIL_HASH, hashOf(key.email()))
                .set(LOGIN_ATTEMPT.CLIENT_ADDRESS, key.clientAddress().value())
                .set(LOGIN_ATTEMPT.FAILURE_COUNT, 0)
                .set(LOGIN_ATTEMPT.LAST_ATTEMPTED_AT, toDatabaseTime(now))
                .onConflict(LOGIN_ATTEMPT.ACCOUNT_KIND, LOGIN_ATTEMPT.EMAIL_HASH, LOGIN_ATTEMPT.CLIENT_ADDRESS)
                .doUpdate()
                .set(LOGIN_ATTEMPT.FAILURE_COUNT, LOGIN_ATTEMPT.FAILURE_COUNT)
                .returning(LOGIN_ATTEMPT.FAILURE_COUNT, LOGIN_ATTEMPT.LAST_ATTEMPTED_AT)
                .fetchSingle(attempt -> new LoginAttempts(key, attempt.getFailureCount(),
                        attempt.getLastAttemptedAt().toInstant()));
    }

    @Override
    public void save(LoginAttempts attempts) {
        dsl.update(LOGIN_ATTEMPT)
                .set(LOGIN_ATTEMPT.FAILURE_COUNT, attempts.failureCount())
                .set(LOGIN_ATTEMPT.LAST_ATTEMPTED_AT, toDatabaseTime(attempts.lastAttemptedAt()))
                .where(matches(attempts.key()))
                .execute();
    }

    @Override
    public void delete(LoginAttemptKey key) {
        dsl.deleteFrom(LOGIN_ATTEMPT).where(matches(key)).execute();
    }

    @Override
    public void deleteAllOf(AccountKind accountKind, EmailAddress email) {
        dsl.deleteFrom(LOGIN_ATTEMPT).where(isAccount(accountKind, email)).execute();
    }

    @Override
    public int deleteAttemptedBefore(Instant instant) {
        return dsl.deleteFrom(LOGIN_ATTEMPT)
                .where(LOGIN_ATTEMPT.LAST_ATTEMPTED_AT.lt(toDatabaseTime(instant)))
                .execute();
    }

    private static Condition matches(LoginAttemptKey key) {
        return isAccount(key.accountKind(), key.email())
                .and(LOGIN_ATTEMPT.CLIENT_ADDRESS.eq(key.clientAddress().value()));
    }

    private static Condition isAccount(AccountKind accountKind, EmailAddress email) {
        return LOGIN_ATTEMPT.ACCOUNT_KIND.eq(accountKind.name()).and(LOGIN_ATTEMPT.EMAIL_HASH.eq(hashOf(email)));
    }

    private static String hashOf(EmailAddress email) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(email.value().toLowerCase(Locale.ROOT).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256을 쓸 수 없습니다", exception);
        }
    }

    private static OffsetDateTime toDatabaseTime(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }
}
