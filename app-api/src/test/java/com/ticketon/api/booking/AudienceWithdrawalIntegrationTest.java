package com.ticketon.api.booking;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** 관객 회원 탈퇴를 실제 HTTP로 본다 — 막는 때, 지우는 것과 남기는 것(#83 완료 조건). */
@DisplayName("관객 회원 탈퇴 (진짜 PostgreSQL · 실제 서버)")
class AudienceWithdrawalIntegrationTest extends BoughtTicketsTestSupport {

    private static final String WITHDRAWAL = "/api/audience/account/withdrawal";

    @Container
    @ServiceConnection
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    @Test
    @DisplayName("공연 전 티켓이 있으면 장수를 알리고 막는다")
    void upcomingTicketsBlock() throws Exception {
        openSales();
        Browser seoyeon = audience();
        buy(seoyeon, holdSeats(seoyeon, 2));

        assertThat(seoyeon.send("GET", WITHDRAWAL, null, 200).get("upcomingTicketCount").asInt()).isEqualTo(2);
        assertThat(seoyeon.send("POST", WITHDRAWAL, null, 409).get("code").asString()).isEqualTo("AUDIENCE_HAS_UPCOMING_TICKETS");
        seoyeon.send("GET", "/api/audience/account", null, 200);
    }

    @Test
    @DisplayName("공연이 끝난 뒤 탈퇴하면 개인정보와 서비스 기록이 없어지고 예매와 결제 기록은 남는다 — 모든 기기에서 로그아웃되고 같은 번호로 다시 가입한다")
    void withdrawsAfterShow() throws Exception {
        openSales();
        Browser seoyeon = audience();
        long booking = buy(seoyeon, holdSeats(seoyeon, 2));
        long accountId = accountOf(booking);
        Map<String, Object> before = accountRow(accountId);
        Browser phone = new Browser();
        phone.send("POST", "/api/auth/audience/login", Map.of("email", before.get("email"), "password", PASSWORD), 200);
        seoyeon.send("PUT", "/api/audience/notification-settings/DAY_BEFORE_REMINDER", Map.of("receives", false), 200);
        assertThat(rowsOf(accountId)).as("지울 것이 있다").isPositive();
        finishSessions();

        assertThat(seoyeon.send("GET", WITHDRAWAL, null, 200).get("upcomingTicketCount").asInt()).isZero();
        seoyeon.send("POST", WITHDRAWAL, null, 204);

        Map<String, Object> after = accountRow(accountId);
        assertThat(after).containsEntry("status", "WITHDRAWN");
        assertThat(after.get("withdrawn_at")).isNotNull();
        for (String personal : List.of("name", "birth_date", "email", "email_lowercase", "phone_number", "password_hash", "email_verified_at")) {
            assertThat(after.get(personal)).as(personal).isNull();
        }
        assertThat(rowsOf(accountId)).isZero();
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM notification_send_record WHERE recipient_address IN (?, ?)", Long.class,
                before.get("email"), before.get("phone_number"))).isZero();
        assertThat(count("SELECT count(*) FROM ticket WHERE event_id = ?")).isEqualTo(2);
        assertThat(count("SELECT count(*) FROM booking WHERE event_id = ? AND status = 'PAID' AND age_group IS NOT NULL")).isEqualTo(1);

        seoyeon.send("GET", "/api/audience/account", null, 401);
        phone.send("GET", "/api/audience/account", null, 401);
        jdbcTemplate.update("""
                INSERT INTO audience_account (status, name, birth_date, email, email_lowercase, phone_number, signed_up_at, email_verified_at)
                VALUES ('ACTIVE', '김서연', '1999-05-01', ?, ?, ?, now(), now())""", before.get("email"), before.get("email_lowercase"),
                before.get("phone_number"));
    }

    @Test
    @DisplayName("표를 취소했으면 공연 전이라도 탈퇴할 수 있다")
    void cancelledTicketsDoNotBlock() throws Exception {
        openSales();
        Browser seoyeon = audience();
        buy(seoyeon, holdSeats(seoyeon, 1));
        jdbcTemplate.update("UPDATE ticket SET cancelled_at = now(), cancellation_reason = 'AUDIENCE_CANCELLATION' WHERE event_id = ?", eventId);

        seoyeon.send("POST", WITHDRAWAL, null, 204);
    }

    @Test
    @DisplayName("이용 정지 중에도 탈퇴할 수 있고 번호만 차단 목록에 남아 다시 가입하지 못한다 — 광고 메일 기록은 지우고, 남긴 신고는 신고자 없이 처리한다")
    void suspendedAudienceWithdraws() throws Exception {
        openSales();
        Browser haneul = audience();
        long booking = buy(haneul, holdSeats(haneul, 1));
        long accountId = accountOf(booking);
        Object phoneNumber = accountRow(accountId).get("phone_number");
        haneul.send("POST", "/api/audience/events/" + publicAddress + "/reports", Map.of("reason", "FALSE_INFORMATION"), 204);
        Browser admin = admin();
        admin.send("POST", "/api/admin/audiences/" + accountId + "/suspension", Map.of("reason", "허위 신고를 되풀이하셨습니다."), 204);
        jdbcTemplate.update("INSERT INTO marketing_unsubscribe_key (audience_account_id, unsubscribe_key) VALUES (?, ?)", accountId, "k".repeat(32));
        jdbcTemplate.update("INSERT INTO marketing_reconfirmation (audience_account_id, notified_at) VALUES (?, now())", accountId);
        finishSessions();

        haneul.send("POST", WITHDRAWAL, null, 204);

        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM audience_blocked_phone_number WHERE phone_number = ?", Long.class, phoneNumber))
                .isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject("""
                SELECT (SELECT count(*) FROM marketing_unsubscribe_key WHERE audience_account_id = ?)
                    + (SELECT count(*) FROM marketing_reconfirmation WHERE audience_account_id = ?)""", Long.class, accountId, accountId)).isZero();
        String reports = "/api/admin/events/" + eventId + "/reports";
        assertThat(admin.send("GET", reports, null, 200).get("reports").get(0).get("reporterEmail").isNull()).isTrue();
        admin.send("POST", reports + "/closing", Map.of("result", "NO_PROBLEM_FOUND"), 204);
        admin.send("POST", "/api/admin/audiences/" + accountId + "/suspension/lift", null, 404);
    }

    @Test
    @DisplayName("결제 결과를 아직 모르는 예매가 있으면 막는다")
    void unsettledPaymentBlocks() throws Exception {
        openSales();
        Browser seoyeon = audience();
        requestPayment(seoyeon, holdSeats(seoyeon, 1), null, 201);

        assertThat(seoyeon.send("POST", WITHDRAWAL, null, 409).get("code").asString()).isEqualTo("AUDIENCE_PAYMENT_IN_PROGRESS");
    }

    @Test
    @DisplayName("탈퇴와 결제 요청이 한꺼번에 와도 탈퇴한 계정에 결제 중인 예매가 생기지 않는다")
    void withdrawalAndPaymentAtOnce() throws Exception {
        openSales();
        Browser seoyeon = audience();
        long hold = holdSeats(seoyeon, 1);

        List<HttpResponse<String>> answers = atOnce(() -> seoyeon.exchange("POST", WITHDRAWAL, null),
                () -> seoyeon.exchange("POST", bookingsPath(hold), paymentRequest(null, "CANCELLATION_POLICY")));

        assertThat(answers).anyMatch(answer -> answer.statusCode() / 100 == 2);
        assertThat(count("""
                SELECT count(*) FROM booking JOIN audience_account account ON account.id = booking.audience_account_id
                WHERE booking.event_id = ? AND account.status = 'WITHDRAWN'""")).isZero();
    }

    private long accountOf(long bookingId) {
        Long id = jdbcTemplate.queryForObject("SELECT audience_account_id FROM booking WHERE id = ?", Long.class, bookingId);
        assertThat(id).isNotNull();
        return id;
    }

    private Map<String, Object> accountRow(long accountId) {
        return jdbcTemplate.queryForMap("SELECT * FROM audience_account WHERE id = ?", accountId);
    }

    /** 알림함과 수신 설정에 남은 줄 수. */
    private long rowsOf(long accountId) {
        Long rows = jdbcTemplate.queryForObject("""
                SELECT (SELECT count(*) FROM audience_notification_inbox WHERE audience_account_id = ?)
                    + (SELECT count(*) FROM audience_notification_preference WHERE audience_account_id = ?)""", Long.class, accountId, accountId);
        assertThat(rows).isNotNull();
        return rows;
    }

    private void finishSessions() {
        jdbcTemplate.update("UPDATE event_date SET calendar_date = calendar_date - 365 WHERE event_id = ?", eventId);
    }
}
