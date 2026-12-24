package com.ticketon.api.eventchange;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;

@DisplayName("주최자 닫기와 다시 열기 (진짜 PostgreSQL · 실제 서버)")
class OrganizerClosingIntegrationTest extends EventChangeTestSupport {

    @Container
    @ServiceConnection
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    private long organizerId;
    private String closing;
    private Browser admin;
    private Browser operator;
    private String operatorEmail;

    @BeforeEach
    void joinOperator() throws Exception {
        organizerId = jdbcTemplate.queryForObject("SELECT organizer_id FROM event WHERE id = ?", Long.class, eventId);
        closing = "/api/organizer/organizers/" + organizerId + "/closing";
        admin = admin();
        operatorEmail = "operator-" + organizerId + "@example.com";
        operator = staff(operatorEmail, "운영" + organizerId);
        jdbcTemplate.update("""
                INSERT INTO staff_membership (organizer_id, staff_account_id, role, started_at)
                SELECT ?, id, 'OPERATOR', now() - interval '5 days' FROM staff_account WHERE email = ?""", organizerId, operatorEmail);
    }

    private Browser staff(String email, String nickname) throws Exception {
        jdbcTemplate.update("""
                INSERT INTO staff_account (status, name, nickname, email, email_lowercase, password_hash, signed_up_at, email_verified_at)
                VALUES ('ACTIVE', '이운영', ?, ?, ?, ?, now() - interval '30 days', now() - interval '30 days')""",
                nickname, email, email, passwordHash());
        Browser browser = new Browser();
        browser.send("POST", "/api/auth/staff/login", Map.of("email", email, "password", PASSWORD), 200);
        return browser;
    }

    private void settle() {
        jdbcTemplate.update("UPDATE event SET status = 'SETTLED', ended_at = now() - interval '20 days' WHERE id = ?", eventId);
    }

    private String organizerStatus() {
        return jdbcTemplate.queryForObject("SELECT status FROM organizer WHERE id = ?", String.class, organizerId);
    }

    private Map<String, Object> application(String name, Long reopeningOrganizerId) {
        Map<String, Object> body = new HashMap<>(Map.of("organizerType", "GROUP", "name", name, "contactPhoneNumber", "010-1357-2468",
                "email", "reopen-" + organizerId + "@example.com", "eventHistoryOrPlan", "쉬던 단원들이 다시 모여 5월에 신작을 올립니다.",
                "businessStatus", "NON_BUSINESS",
                "settlementAccount", Map.of("bankName", "새벽은행", "accountNumber", "110-000-004410", "accountHolder", "박정훈")));
        body.put("reopeningOrganizerId", reopeningOrganizerId);
        return body;
    }

    private JsonNode home(Browser staff) throws Exception {
        return staff.send("GET", "/api/organizer/home", null, 200);
    }

    private List<String> workOf(long applicationId) throws Exception {
        return admin.send("GET", "/api/admin/work-queue", null, 200).get("items").valueStream()
                .filter(item -> item.get("targetId").asLong() == applicationId && item.get("kind").asString().startsWith("ORGANIZER_"))
                .map(item -> item.get("kind").asString()).toList();
    }

    private List<String> mailsTo(String address) {
        return jdbcTemplate.queryForList("SELECT kind FROM notification_send_record WHERE recipient_address = ? ORDER BY id", String.class,
                address);
    }

    private static String review(long applicationId) {
        return "/api/admin/organizer-applications/" + applicationId;
    }

    @Test
    @DisplayName("정산이 끝나지 않은 행사나 미수금이 있으면 닫지 못한다. 작성 중인 행사는 막지 않고, 운영자는 닫지 못한다")
    void blockedUntilSettled() throws Exception {
        assertThat(junghoon.send("GET", closing, null, 200).get("closable").asBoolean()).as("작성 중").isTrue();
        openSales();
        JsonNode blocked = junghoon.send("GET", closing, null, 200);
        assertThat(blocked.get("closable").asBoolean()).isFalse();
        assertThat(blocked.get("unsettledEvents").valueStream().map(event -> event.get("title").asString() + event.get("status").asString()))
                .containsExactly(TITLE + "ON_SALE");
        assertThat(codeOf(junghoon.send("POST", closing, null, 409))).isEqualTo("ORGANIZER_HAS_UNSETTLED_EVENT");

        settle();
        jdbcTemplate.update("""
                INSERT INTO settlement (event_id, organizer_id, sales, refunds, compensation, delay_refund, fee, previous_receivable, bank_name,
                    account_number, account_holder, completed_at)
                VALUES (?, ?, 0, 0, 36000, 0, 0, 0, '새벽은행', '110-123', '박정훈', now())""", eventId, organizerId);
        jdbcTemplate.update("""
                INSERT INTO organizer_receivable (organizer_id, event_id, amount, arisen_at, status)
                VALUES (?, ?, 36000, now(), 'OPEN')""", organizerId, eventId);
        assertThat(junghoon.send("GET", closing, null, 200).get("openReceivable").asLong()).isEqualTo(36_000);
        assertThat(codeOf(junghoon.send("POST", closing, null, 409))).isEqualTo("ORGANIZER_HAS_RECEIVABLE");

        assertThat(codeOf(operator.send("POST", closing, null, 403))).isEqualTo("OWNER_ONLY_ACTION");
        assertThat(organizerStatus()).isEqualTo("ACTIVE");
    }

    @Test
    @DisplayName("닫으면 전원의 소속이 끝나고 행사 페이지는 남는다. 닫을 때 소유자만 다시 열기를 신청하고, 승인되면 같은 주최자에 이력이 이어진다")
    void closeAndReopen() throws Exception {
        openSales();
        settle();
        junghoon.send("POST", closing, null, 204);

        assertThat(organizerStatus()).isEqualTo("CLOSED");
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM staff_membership WHERE ended_at IS NULL AND organizer_id = ?",
                Long.class, organizerId)).isZero();
        assertThat(mailsTo(operatorEmail)).containsExactly("REMOVED_FROM_STAFF");
        assertThat(codeOf(junghoon.send("GET", closing, null, 403))).isIn("NOT_ORGANIZER_STAFF", "ORGANIZER_NOT_ACTIVE");
        assertThat(new Browser().send("GET", "/api/public/events/" + publicAddress, null, 200).get("organizerClosed").asBoolean()).isTrue();
        assertThat(home(operator).get("reopenableOrganizers")).isEmpty();
        JsonNode reopenable = home(junghoon).get("reopenableOrganizers");
        assertThat(reopenable).hasSize(1);
        assertThat(reopenable.get(0).get("organizerId").asLong()).isEqualTo(organizerId);

        String name = reopenable.get(0).get("organizerName").asString();
        assertThat(codeOf(operator.send("POST", "/api/organizer/applications", application(name, organizerId), 403)))
                .isEqualTo("REOPENING_BY_LAST_OWNER_ONLY");
        JsonNode submitted = junghoon.send("POST", "/api/organizer/applications", application(name, organizerId), 201);
        assertThat(submitted.get("kind").asString()).isEqualTo("REOPENING");
        long first = submitted.get("applicationId").asLong();
        assertThat(workOf(first)).containsExactly("ORGANIZER_REOPENING");
        JsonNode review = admin.send("GET", review(first), null, 200);
        assertThat(review.get("similarClosedOrganizers")).isEmpty();
        JsonNode history = review.get("reopeningHistory");
        assertThat(history.get("applicantWasLastOwner").asBoolean()).isTrue();
        assertThat(history.get("pastEventCount").asInt()).isEqualTo(1);
        assertThat(history.get("lastEventDate").asString()).isEqualTo("2027-05-09");
        assertThat(history.get("organizerCancellationCount").asInt()).isZero();
        assertThat(history.get("suspensionCount").asInt()).isZero();

        String notified = "reopen-" + organizerId + "@example.com";
        admin.send("POST", review(first) + "/rejection", Map.of("reason", "정보가 부족함"), 200);
        assertThat(organizerStatus()).isEqualTo("CLOSED");
        assertThat(home(junghoon).get("rejectedApplication").get("kind").asString()).isEqualTo("REOPENING");
        long second = junghoon.send("POST", "/api/organizer/applications", application(name, organizerId), 201).get("applicationId").asLong();
        admin.send("POST", review(second) + "/approval", null, 200);

        assertThat(organizerStatus()).isEqualTo("ACTIVE");
        assertThat(mailsTo(notified)).containsExactly("REOPEN_REJECTED", "REOPEN_APPROVED");
        assertThat(jdbcTemplate.queryForList("""
                SELECT role || CASE WHEN ended_at IS NULL THEN ' 지금' ELSE ' 지난' END FROM staff_membership
                WHERE organizer_id = ? ORDER BY id""", String.class, organizerId)).containsExactly("OWNER 지난", "OPERATOR 지난", "OWNER 지금");
        assertThat(home(junghoon).get("reopenableOrganizers")).isEmpty();
        assertThat(junghoon.send("GET", closing, null, 200).get("closable").asBoolean()).isTrue();
        assertThat(jdbcTemplate.queryForObject("SELECT settlement_account_number FROM organizer WHERE id = ?", String.class, organizerId))
                .isEqualTo("110-000-004410");
    }

    @Test
    @DisplayName("닫고 같은 이름으로 새로 신청하면 관리자가 다시 열기로 돌리고, 승인하면 새 주최자가 아니라 닫힌 주최자가 열린다")
    void newApplicationTurnedIntoReopening() throws Exception {
        settle();
        junghoon.send("POST", closing, null, 204);
        String name = jdbcTemplate.queryForObject("SELECT name FROM organizer WHERE id = ?", String.class, organizerId);
        long applicationId = junghoon.send("POST", "/api/organizer/applications", application(name, null), 201).get("applicationId").asLong();
        assertThat(workOf(applicationId)).containsExactly("ORGANIZER_APPLICATION");
        JsonNode similar = admin.send("GET", review(applicationId), null, 200).get("similarClosedOrganizers");
        assertThat(similar.get(0).get("organizerId").asLong()).isEqualTo(organizerId);

        assertThat(codeOf(admin.send("POST", review(applicationId) + "/reopening", Map.of("closedOrganizerId", 999_999), 404)))
                .isEqualTo("ORGANIZER_NOT_CLOSED");
        admin.send("POST", review(applicationId) + "/reopening", Map.of("closedOrganizerId", organizerId), 204);
        assertThat(workOf(applicationId)).containsExactly("ORGANIZER_REOPENING");
        assertThat(codeOf(admin.send("POST", review(applicationId) + "/reopening", Map.of("closedOrganizerId", organizerId), 409)))
                .isEqualTo("APPLICATION_ALREADY_REOPENING");

        assertThat(admin.send("POST", review(applicationId) + "/approval", null, 200).get("organizerId").asLong()).isEqualTo(organizerId);
        assertThat(organizerStatus()).isEqualTo("ACTIVE");
        assertThat(jdbcTemplate.queryForList("""
                SELECT operation_kind FROM admin_operation_record WHERE target_kind = 'ORGANIZER_APPLICATION' AND target_id = ? ORDER BY id""",
                String.class, applicationId)).containsExactly("TURN_APPLICATION_INTO_REOPENING", "APPROVE_ORGANIZER_REOPENING");
    }
}
