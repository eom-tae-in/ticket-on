package com.ticketon.api.eventchange;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;

/** 관리자가 관객을 찾아 이용을 정지하고 푼다(#125). Docker가 없는 환경에서는 건너뛴다. */
@DisplayName("관객 이용 정지 (진짜 PostgreSQL · 실제 서버)")
class AudienceSuspensionIntegrationTest extends EventChangeTestSupport {

    private static final String AUDIENCES = "/api/admin/audiences";
    private static final String REASON = "같은 내용의 허위 신고를 되풀이하셨습니다.";

    @Container
    @ServiceConnection
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    @Test
    @DisplayName("정지하면 새 예매와 신고가 막히고, 산 표를 보고 취소하는 것은 된다. 해제하면 다시 예매한다")
    void suspendAndLift() throws Exception {
        openSales();
        Browser haneul = audience();
        long booking = buySeats(haneul, 1);
        gatewayRefunds();
        String email = emailOf(booking);
        String phoneNumber = jdbcTemplate.queryForObject("SELECT phone_number FROM audience_account WHERE email = ?", String.class, email);
        haneul.send("POST", "/api/audience/events/" + publicAddress + "/reports", Map.of("reason", "FALSE_INFORMATION"), 204);
        Browser admin = admin();

        JsonNode found = find(admin, email.toUpperCase(), 200);
        long id = found.get("audienceAccountId").asLong();
        assertThat(found.get("recentReports").asInt()).isEqualTo(1);
        assertThat(found.get("suspendable").asBoolean()).isTrue();
        assertThat(find(admin, phoneNumber.replaceFirst("010(.{4})", "010-$1-"), 200).get("audienceAccountId").asLong()).isEqualTo(id);
        assertThat(codeOf(find(admin, phoneNumber.substring(3), 404))).isEqualTo("AUDIENCE_NOT_FOUND");

        suspend(admin, id, 204);

        assertThat(codeOf(suspend(admin, id, 409))).isEqualTo("AUDIENCE_ALREADY_SUSPENDED");
        assertThat(codeOf(haneul.send("POST", holdsPath(), Map.of("sessionIds", List.of(saturday)), 409))).isEqualTo("AUDIENCE_SUSPENDED");
        assertThat(codeOf(haneul.send("POST", "/api/audience/events/" + publicAddress + "/reports", Map.of("reason", "SUSPECTED_FRAUD"), 409))).isEqualTo("AUDIENCE_SUSPENDED");
        awaitNotices("AUDIENCE_SUSPENDED", 1);
        assertThat(notices("AUDIENCE_SUSPENDED").getFirst()).contains(REASON).contains("이미 산 표는 그대로");
        long ticket = count("SELECT id FROM ticket WHERE event_id = ?");
        haneul.send("GET", "/api/audience/tickets/" + ticket, null, 200);
        haneul.send("POST", "/api/audience/events/" + publicAddress + "/cancellation", Map.of("choices", List.of(Map.of("ticketId", ticket, "count", 1)),
                "expectedReturnAmount", 50_000), 200);

        admin.send("POST", AUDIENCES + "/" + id + "/suspension/lift", null, 204);

        start(haneul, saturday);
        awaitNotices("AUDIENCE_SUSPENSION_LIFTED", 1);
        JsonNode history = find(admin, email, 200);
        assertThat(history.get("suspended").asBoolean()).isFalse();
        assertThat(history.get("suspensions").get(0).get("reason").asString()).isEqualTo(REASON);
        assertThat(history.get("suspensions").get(0).get("liftedAt").isNull()).isFalse();
        assertThat(jdbcTemplate.queryForList("SELECT summary FROM admin_operation_record WHERE target_kind = 'AUDIENCE_ACCOUNT' AND target_id = ? ORDER BY id",
                String.class, id)).containsExactly("관객 이용 정지", "관객 이용 정지 해제");
        assertThat(codeOf(admin.send("POST", AUDIENCES + "/" + id + "/suspension/lift", null, 409))).isEqualTo("AUDIENCE_NOT_SUSPENDED");
    }

    private JsonNode find(Browser admin, String keyword, int expectedStatus) throws Exception {
        return admin.send("POST", AUDIENCES + "/search", Map.of("keyword", keyword), expectedStatus);
    }

    private JsonNode suspend(Browser admin, long id, int expectedStatus) throws Exception {
        return admin.send("POST", AUDIENCES + "/" + id + "/suspension", Map.of("reason", REASON), expectedStatus);
    }

    private String emailOf(long bookingId) {
        return jdbcTemplate.queryForObject("""
                SELECT audience_account.email FROM audience_account JOIN booking ON booking.audience_account_id = audience_account.id
                WHERE booking.id = ?""", String.class, bookingId);
    }
}
