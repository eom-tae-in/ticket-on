package com.ticketon.api.eventchange;

import static org.assertj.core.api.Assertions.assertThat;

import com.ticketon.application.account.port.in.SendWaitingMarketingMailsUseCase;
import com.ticketon.application.notification.port.out.EmailSendPort;
import com.ticketon.common.KoreanTime;
import com.ticketon.domain.notification.EmailMessage;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;

/** 마케팅 발송과 수신 거부(#133). Docker가 없는 환경에서는 건너뛴다. */
@DisplayName("마케팅 발송과 수신 거부 (진짜 PostgreSQL · 실제 서버)")
class MarketingMailIntegrationTest extends EventChangeTestSupport {

    private static final String MAILS = "/api/admin/marketing-mails";
    private static final String UNSUBSCRIBE_LINK = "수신 거부: http://localhost:3000/unsubscribe/";

    @Container
    @ServiceConnection
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    @MockitoSpyBean
    private EmailSendPort emailSendPort;

    @Autowired
    private SendWaitingMarketingMailsUseCase sendWaitingMarketingMailsUseCase;

    @Test
    @DisplayName("동의 중인 사람에게만 (광고) 메일이 가고, 보내기 전에 철회한 사람은 빠진다")
    void sendsOnlyToAgreed() throws Exception {
        Browser admin = admin();
        assertThat(codeOf(admin.send("POST", MAILS, mail("아무도 없음"), 409))).isEqualTo("MARKETING_RECIPIENT_NOT_FOUND");
        String haneul = agreedAudience();
        String minjae = agreedAudience();
        String seoyeon = agreedAudience();
        String suspended = agreedAudience();
        String never = newAudience();
        consent(seoyeon, false);
        jdbcTemplate.update("UPDATE audience_account SET status = 'SUSPENDED' WHERE email = ?", suspended);

        assertThat(admin.send("GET", MAILS, null, 200).get("recipients").asInt()).isEqualTo(2);
        assertThat(admin.send("POST", MAILS, mail("3월에 새로 열린 공연"), 201).get("recipients").asInt()).isEqualTo(2);
        assertThat(codeOf(admin.send("POST", MAILS, mail("(광고) 3월에 새로 열린 공연"), 409))).isEqualTo("MARKETING_MAIL_ALREADY_SENT");
        consent(minjae, false);
        assertThat(sendWaitingMarketingMailsUseCase.sendWaiting()).isEqualTo(1);
        assertThat(sendWaitingMarketingMailsUseCase.sendWaiting()).isZero();

        assertThat(mailsTo(haneul)).singleElement().satisfies(sent -> {
            assertThat(sent.subject().value()).isEqualTo("(광고) 3월에 새로 열린 공연");
            assertThat(sent.body()).contains("봄 공연을 소개합니다.", "ticket-on · contact@example.com", UNSUBSCRIBE_LINK);
        });
        for (String email : List.of(minjae, seoyeon, suspended, never)) {
            assertThat(mailsTo(email)).as(email).isEmpty();
        }
        assertThat(admin.send("GET", MAILS, null, 200).get("recent").get(0).get("waiting").asInt()).isZero();
        assertThat(jdbcTemplate.queryForList("SELECT summary FROM admin_operation_record WHERE target_kind = 'MARKETING_MAIL'", String.class))
                .containsExactly("마케팅 발송 — '3월에 새로 열린 공연' · 2명");
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM audience_notification_inbox WHERE kind = 'MARKETING_MAIL'", Long.class)).isZero();

        String key = keyIn(mailsTo(haneul).getFirst().body());
        Browser anyone = new Browser();
        String today = LocalDate.now(KoreanTime.ZONE).toString();
        assertThat(unsubscribe(anyone, key, 200).get("withdrawnOn").asString()).isEqualTo(today);
        assertThat(unsubscribe(anyone, key, 200).get("withdrawnOn").asString()).isEqualTo(today);

        assertThat(mailsTo(haneul)).hasSize(2).last().satisfies(result -> {
            assertThat(result.subject().value()).isEqualTo("마케팅 수신 동의 철회가 처리되었습니다");
        });
        assertThat(admin.send("GET", MAILS, null, 200).get("recipients").asInt()).isZero();
        assertThat(codeOf(unsubscribe(anyone, "x".repeat(32), 404))).isEqualTo("UNSUBSCRIBE_LINK_INVALID");
        assertThat(codeOf(unsubscribe(anyone, "short", 404))).isEqualTo("UNSUBSCRIBE_LINK_INVALID");
    }

    @Test
    @DisplayName("나에게 먼저 보내기는 관리자에게만 가고 발송 기록에 남지 않는다. 주최자는 부르지 못한다")
    void sendsTestToSelf() throws Exception {
        Browser admin = admin();
        String adminEmail = jdbcTemplate.queryForObject("SELECT email FROM admin_account ORDER BY id DESC LIMIT 1", String.class);

        admin.send("POST", MAILS + "/test", mail("미리 보기"), 204);

        assertThat(mailsTo(adminEmail)).singleElement().satisfies(sent -> {
            assertThat(sent.subject().value()).isEqualTo("(광고) 미리 보기");
            assertThat(sent.body()).doesNotContain("/unsubscribe/");
        });
        assertThat(admin.send("GET", MAILS, null, 200).get("recent").valueStream().map(item -> item.get("title").asString()))
                .doesNotContain("미리 보기");
        admin.send("POST", MAILS + "/test", mail("(광고)"), 400);
        junghoon.send("GET", MAILS, null, 401);
    }

    private static Map<String, Object> mail(String title) {
        return Map.of("title", title, "body", "봄 공연을 소개합니다.");
    }

    private static JsonNode unsubscribe(Browser browser, String key, int expectedStatus) throws Exception {
        return browser.send("POST", "/api/public/marketing-unsubscriptions/" + key, null, expectedStatus);
    }

    private static String keyIn(String body) {
        int start = body.indexOf(UNSUBSCRIBE_LINK) + UNSUBSCRIBE_LINK.length();
        return body.substring(start, start + 32);
    }

    private String newAudience() throws Exception {
        audience();
        return jdbcTemplate.queryForObject("SELECT email FROM audience_account ORDER BY id DESC LIMIT 1", String.class);
    }

    private String agreedAudience() throws Exception {
        String email = newAudience();
        consent(email, true);
        return email;
    }

    private void consent(String email, boolean agreed) {
        jdbcTemplate.update("""
                INSERT INTO audience_consent_record (audience_account_id, item, agreed, recorded_at)
                SELECT id, 'MARKETING', ?, now() - interval '1 minute' FROM audience_account WHERE email = ?""", agreed, email);
    }

    private List<EmailMessage> mailsTo(String email) {
        return Mockito.mockingDetails(emailSendPort).getInvocations().stream().map(call -> (EmailMessage) call.getArgument(0))
                .filter(sent -> sent.recipientAddress().equals(email)).toList();
    }
}
