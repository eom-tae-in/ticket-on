package com.ticketon.application.account.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

import com.ticketon.application.account.port.in.ResendVerificationMailCommand;
import com.ticketon.common.FixedTokenGenerator;
import com.ticketon.common.MutableClock;
import com.ticketon.common.WebAddress;
import com.ticketon.domain.account.AccountKind;
import com.ticketon.domain.account.EmailAddress;
import com.ticketon.domain.account.EmailVerificationToken;
import com.ticketon.domain.account.StaffEmailVerificationToken;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

@DisplayName("인증 메일 다시 보내기 유스케이스 (docs/01 \"인증 메일을 못 받았을 때\")")
class ResendVerificationMailServiceTest {

    private static final LocalDateTime RESEND_TIME = LocalDateTime.of(2026, 10, 15, 18, 0);

    private static final String FIRST_TOKEN = "firstAAAAAAAAAAAAAAAAAAAAAAAAAAA";

    private static final String NEW_TOKEN = "newAAAAAAAAAAAAAAAAAAAAAAAAAAAAA";

    private static final String EMAIL = "seoyun@example.com";

    private static final String PHONE = "010-1234-5678";

    private final FakeAudienceAccountRepository audienceAccountRepository = new FakeAudienceAccountRepository();
    private final FakeStaffAccountRepository staffAccountRepository = new FakeStaffAccountRepository();
    private final FakeEmailVerificationTokenRepository audienceTokens = new FakeEmailVerificationTokenRepository();
    private final FakeStaffEmailVerificationTokenRepository staffTokens = new FakeStaffEmailVerificationTokenRepository();
    private final RecordingEmailSendPort emailSendPort = new RecordingEmailSendPort();
    private final MutableClock clock = MutableClock.at(RESEND_TIME);
    private final StoredAudienceAccounts audienceAccounts = new StoredAudienceAccounts(audienceAccountRepository);
    private final StoredStaffAccounts staffAccounts = new StoredStaffAccounts(staffAccountRepository);

    private final ResendVerificationMailService service = new ResendVerificationMailService(audienceAccountRepository,
            audienceTokens, staffAccountRepository, staffTokens, emailSendPort, new FixedTokenGenerator(NEW_TOKEN),
            WebAddress.of("https://ticket-on.example"), clock);

    @Test
    @DisplayName("인증 대기 관객이면 앞의 링크를 대체하고, 지금부터 24시간짜리 새 링크를 관객 메일로 보낸다. 링크에 돌아갈 화면이 실린다")
    void resendsToPendingAudience() {
        long id = audienceAccounts.pending(EMAIL, PHONE);
        audienceTokens.add(EmailVerificationToken.issue(FIRST_TOKEN, id, StoredAudienceAccounts.SIGNUP_TIME));

        service.resend(command(AccountKind.AUDIENCE, "SEOYUN@Example.com"));

        Instant now = clock.instant();
        assertThat(audienceTokens.findByValue(FIRST_TOKEN).orElseThrow().replacedAt()).contains(now);
        assertThat(audienceTokens.findByValue(NEW_TOKEN)).contains(EmailVerificationToken.issue(NEW_TOKEN, id, now));
        assertThat(emailSendPort.sentMessages()).singleElement().satisfies(mail -> {
            assertThat(mail.recipientAddress()).isEqualTo(EMAIL);
            assertThat(mail.body()).contains("https://ticket-on.example/verify-email?token=" + NEW_TOKEN
                    + "&returnPath=%2Fevents%2F12");
        });
    }

    @Test
    @DisplayName("인증 대기 운영진이면 [주최] 메일로 새 링크를 보낸다 — 같은 이메일의 관객 가입은 건드리지 않는다")
    void resendsToPendingStaff() {
        long audienceId = audienceAccounts.pending(EMAIL, PHONE);
        audienceTokens.add(EmailVerificationToken.issue(FIRST_TOKEN, audienceId, StoredAudienceAccounts.SIGNUP_TIME));
        long staffId = staffAccounts.pending(EMAIL, "조용한고래");

        service.resend(command(AccountKind.STAFF, EMAIL));

        assertThat(staffTokens.savedTokens())
                .containsExactly(StaffEmailVerificationToken.issue(NEW_TOKEN, staffId, clock.instant()));
        assertThat(audienceTokens.findByValue(FIRST_TOKEN).orElseThrow().replacedAt()).isEmpty();
        assertThat(emailSendPort.sentMessages()).singleElement().satisfies(mail -> {
            assertThat(mail.subject().value()).startsWith("[주최]");
            assertThat(mail.body()).contains("/organizer/verify-email?token=" + NEW_TOKEN + "&returnPath=%2Fevents%2F12");
        });
    }

    @Test
    @DisplayName("유효 시간이 지났어도 가입이 아직 남아 있으면 새 링크를 보낸다")
    void resendsAfterExpiry() {
        long id = audienceAccounts.pending(EMAIL, PHONE);
        audienceTokens.add(EmailVerificationToken.issue(FIRST_TOKEN, id, StoredAudienceAccounts.SIGNUP_TIME));
        clock.advance(Duration.ofDays(1));

        service.resend(command(AccountKind.AUDIENCE, EMAIL));

        assertThat(audienceTokens.findByValue(NEW_TOKEN)).isPresent();
    }

    @Test
    @DisplayName("메일을 보낸 지 1분이 지나기 전에는 다시 보내지 않고 앞의 링크도 그대로 둔다. 1분이 지나면 다시 보낸다")
    void ignoresRequestsWithinInterval() {
        long audienceId = audienceAccounts.pending(EMAIL, PHONE);
        audienceTokens.add(EmailVerificationToken.issue(FIRST_TOKEN, audienceId, clock.instant()));
        long staffId = staffAccounts.pending(EMAIL, "조용한고래");
        staffTokens.add(StaffEmailVerificationToken.issue(FIRST_TOKEN, staffId, clock.instant()));
        clock.advance(Duration.ofSeconds(59));

        service.resend(command(AccountKind.AUDIENCE, EMAIL));
        service.resend(command(AccountKind.STAFF, EMAIL));

        assertThat(emailSendPort.sentMessages()).isEmpty();
        assertThat(audienceTokens.findByValue(FIRST_TOKEN).orElseThrow().replacedAt()).isEmpty();

        clock.advance(Duration.ofSeconds(1));
        service.resend(command(AccountKind.AUDIENCE, EMAIL));

        assertThat(emailSendPort.sentMessages()).hasSize(1);
    }

    @Test
    @DisplayName("가입한 적 없는 이메일이나 이미 인증한 계정이면 아무것도 보내지 않는다 — 부른 쪽에도 알리지 않는다")
    void ignoresUnknownAndVerified() {
        audienceAccounts.active(EMAIL, PHONE);

        service.resend(command(AccountKind.AUDIENCE, EMAIL));
        service.resend(command(AccountKind.AUDIENCE, "other@example.com"));
        service.resend(command(AccountKind.STAFF, EMAIL));

        assertThat(emailSendPort.sentMessages()).isEmpty();
        assertThat(audienceTokens.savedTokens()).isEmpty();
    }

    @Test
    @DisplayName("메일을 보내지 못하면 예외를 던져 새 링크를 되돌리게 한다")
    void failsWhenMailIsNotSent() {
        audienceAccounts.pending(EMAIL, PHONE);
        emailSendPort.failWith("메일 서버 응답 없음");

        assertThatIllegalStateException().isThrownBy(() -> service.resend(command(AccountKind.AUDIENCE, EMAIL)))
                .withMessageContaining("메일 서버 응답 없음");
    }

    @ParameterizedTest
    @EnumSource(value = AccountKind.class, names = {"ADMIN", "CHECKIN"})
    @DisplayName("이메일 인증을 하지 않는 계정 종류는 받지 않는다")
    void rejectsKindsWithoutVerification(AccountKind kind) {
        assertThatIllegalArgumentException().isThrownBy(() -> command(kind, EMAIL));
    }

    private static ResendVerificationMailCommand command(AccountKind kind, String email) {
        return new ResendVerificationMailCommand(kind, EmailAddress.of(email), Optional.of("/events/12"));
    }
}
