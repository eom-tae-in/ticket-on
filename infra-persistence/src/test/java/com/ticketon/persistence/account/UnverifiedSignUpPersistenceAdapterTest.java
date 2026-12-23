package com.ticketon.persistence.account;

import static com.ticketon.persistence.jooq.Tables.AUDIENCE_ACCOUNT;
import static com.ticketon.persistence.jooq.Tables.AUDIENCE_CONSENT_RECORD;
import static com.ticketon.persistence.jooq.Tables.AUDIENCE_OAUTH_LINK;
import static com.ticketon.persistence.jooq.Tables.STAFF_ACCOUNT;
import static org.assertj.core.api.Assertions.assertThat;

import com.ticketon.common.KoreanTime;
import com.ticketon.domain.account.AudienceAccount;
import com.ticketon.domain.account.AudiencePersonalInformation;
import com.ticketon.domain.account.EmailAvailability;
import com.ticketon.domain.account.EmailVerificationToken;
import com.ticketon.domain.account.Nickname;
import com.ticketon.domain.account.NicknameAvailability;
import com.ticketon.domain.account.PasswordHash;
import com.ticketon.domain.account.PhoneNumberAvailability;
import com.ticketon.domain.account.SignupConsentChoices;
import com.ticketon.domain.account.StaffAccount;
import com.ticketon.domain.account.StaffEmailVerificationToken;
import com.ticketon.domain.account.StaffPersonalInformation;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import org.flywaydb.core.Flyway;
import org.jooq.CloseableDSLContext;
import org.jooq.impl.DSL;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * 진짜 PostgreSQL에서 제때 인증하지 않은 가입을 지운다. Docker가 없는 환경에서는 건너뛴다.
 */
@Testcontainers(disabledWithoutDocker = true)
@DisplayName("제때 인증하지 않은 가입 지우기 (진짜 PostgreSQL)")
class UnverifiedSignUpPersistenceAdapterTest {

    private static final Instant SIGNUP_TIME = KoreanTime.toInstant(LocalDateTime.of(2026, 10, 15, 10, 0));

    private static final Instant A_DAY_LATER = SIGNUP_TIME.plus(Duration.ofHours(24));

    private static final PasswordHash PASSWORD_HASH = new PasswordHash("{test}hashed-password");

    @Container
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    private static CloseableDSLContext dsl;

    private UnverifiedSignUpPersistenceAdapter adapter;
    private AudienceAccountPersistenceAdapter audienceAccounts;
    private EmailVerificationTokenPersistenceAdapter audienceTokens;
    private StaffAccountPersistenceAdapter staffAccounts;
    private StaffEmailVerificationTokenPersistenceAdapter staffTokens;

    @BeforeAll
    static void migrate() {
        Flyway.configure()
                .dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
                .load()
                .migrate();
        dsl = DSL.using(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
    }

    @AfterAll
    static void close() {
        dsl.close();
    }

    @BeforeEach
    void prepare() {
        dsl.truncate(AUDIENCE_ACCOUNT).cascade().execute();
        dsl.truncate(STAFF_ACCOUNT).cascade().execute();
        adapter = new UnverifiedSignUpPersistenceAdapter(dsl);
        audienceAccounts = new AudienceAccountPersistenceAdapter(dsl);
        audienceTokens = new EmailVerificationTokenPersistenceAdapter(dsl);
        staffAccounts = new StaffAccountPersistenceAdapter(dsl);
        staffTokens = new StaffEmailVerificationTokenPersistenceAdapter(dsl);
    }

    @Test
    @DisplayName("24시간이 되는 순간부터 지운다 — 동의 기록과 카카오 연결까지 지워지고, 같은 번호와 이메일로 다시 가입할 수 있다")
    void deletesExpiredAudienceSignUp() {
        long id = audienceSignUp("seoyun@example.com", "010-1234-5678");
        dsl.insertInto(AUDIENCE_OAUTH_LINK)
                .set(AUDIENCE_OAUTH_LINK.PROVIDER, "KAKAO")
                .set(AUDIENCE_OAUTH_LINK.PROVIDER_USER_ID, "kakao-1")
                .set(AUDIENCE_OAUTH_LINK.AUDIENCE_ACCOUNT_ID, id)
                .set(AUDIENCE_OAUTH_LINK.LINKED_AT, SIGNUP_TIME.atOffset(ZoneOffset.UTC))
                .execute();

        assertThat(adapter.deleteExpiredAudienceSignUps(A_DAY_LATER.minusSeconds(1))).isZero();
        assertThat(adapter.deleteExpiredAudienceSignUps(A_DAY_LATER)).isEqualTo(1);

        assertThat(audienceAccounts.findById(id)).isEmpty();
        assertThat(dsl.fetchCount(AUDIENCE_CONSENT_RECORD)).isZero();
        assertThat(dsl.fetchCount(AUDIENCE_OAUTH_LINK)).isZero();
        assertThat(audienceSignUp("seoyun@example.com", "010-1234-5678")).isNotEqualTo(id);
    }

    @Test
    @DisplayName("인증 메일을 다시 받았으면 마지막 링크를 보낸 때부터 24시간을 센다")
    void countsFromLastLink() {
        long id = audienceSignUp("seoyun@example.com", "010-1234-5678");
        Instant resentAt = SIGNUP_TIME.plus(Duration.ofHours(20));
        audienceTokens.replaceTokensOf(id, resentAt);
        audienceTokens.add(EmailVerificationToken.issue("resentAAAAAAAAAAAAAAAAAAAAAAAAAA", id, resentAt));

        assertThat(adapter.deleteExpiredAudienceSignUps(A_DAY_LATER)).isZero();
        assertThat(adapter.deleteExpiredAudienceSignUps(resentAt.plus(Duration.ofHours(24)))).isEqualTo(1);
    }

    @Test
    @DisplayName("인증을 마친 계정은 링크의 유효 시간이 지나도 지우지 않는다")
    void keepsVerifiedAccount() {
        long id = audienceSignUp("seoyun@example.com", "010-1234-5678");
        AudienceAccount account = audienceAccounts.findById(id).orElseThrow();
        account.verifyEmail(SIGNUP_TIME.plusSeconds(60));
        audienceAccounts.saveEmailVerification(account);

        assertThat(adapter.deleteExpiredAudienceSignUps(A_DAY_LATER)).isZero();
        assertThat(audienceAccounts.findById(id)).isPresent();
    }

    @Test
    @DisplayName("다른 요청이 잠가 둔 가입은 기다리지 않고 건너뛴다")
    void skipsLockedSignUp() {
        long id = audienceSignUp("seoyun@example.com", "010-1234-5678");
        try (CloseableDSLContext another = DSL.using(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())) {
            another.transaction(resending -> {
                new AudienceAccountPersistenceAdapter(resending.dsl()).findByIdForUpdate(id);

                assertThat(adapter.deleteExpiredAudienceSignUps(A_DAY_LATER)).isZero();
            });
        }
        assertThat(adapter.deleteExpiredAudienceSignUps(A_DAY_LATER)).isEqualTo(1);
    }

    @Test
    @DisplayName("운영진 가입도 같다 — 닉네임까지 풀린다")
    void deletesExpiredStaffSignUp() {
        long id = staffSignUp();

        assertThat(adapter.deleteExpiredStaffSignUps(A_DAY_LATER.minusSeconds(1))).isZero();
        assertThat(adapter.deleteExpiredStaffSignUps(A_DAY_LATER)).isEqualTo(1);

        assertThat(staffAccounts.findById(id)).isEmpty();
        assertThat(staffAccounts.nicknameAvailability(Nickname.of("조용한고래"))).isEqualTo(NicknameAvailability.AVAILABLE);
    }

    private long audienceSignUp(String email, String phoneNumber) {
        AudienceAccount account = AudienceAccount.signUp(
                AudiencePersonalInformation.of("한서윤", LocalDate.of(1998, 4, 2), email, phoneNumber), PASSWORD_HASH,
                SignupConsentChoices.agreeingToAllRequired(false), PhoneNumberAvailability.AVAILABLE,
                EmailAvailability.AVAILABLE, SIGNUP_TIME);
        long id = audienceAccounts.add(account).id().getAsLong();
        audienceTokens.add(EmailVerificationToken.issue("verifyAAAAAAAAAAAAAAAAAAAAAAAAAA", id, SIGNUP_TIME));
        return id;
    }

    private long staffSignUp() {
        StaffAccount account = StaffAccount.signUp(StaffPersonalInformation.of("박정훈", "junghoon@example.com"),
                Nickname.of("조용한고래"), PASSWORD_HASH, EmailAvailability.AVAILABLE, NicknameAvailability.AVAILABLE,
                SIGNUP_TIME);
        long id = staffAccounts.add(account).id().getAsLong();
        staffTokens.add(StaffEmailVerificationToken.issue("staffAAAAAAAAAAAAAAAAAAAAAAAAAAA", id, SIGNUP_TIME));
        return id;
    }
}
