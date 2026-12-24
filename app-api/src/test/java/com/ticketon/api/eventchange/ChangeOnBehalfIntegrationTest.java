package com.ticketon.api.eventchange;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;

/** 신고를 받은 관리자가 지연과 출연자 변경을 대신 처리한다(#121). Docker가 없는 환경에서는 건너뛴다. */
@DisplayName("관리자 대신 처리 (진짜 PostgreSQL · 실제 서버)")
class ChangeOnBehalfIntegrationTest extends EventChangeTestSupport {

    @Container
    @ServiceConnection
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    @Test
    @DisplayName("지연을 대신 처리하면 입장한 표에 10%를 돌려주고, 주최자에게 알리고, 신고가 닫힌다")
    void delay() throws Exception {
        openSales();
        Browser seoyeon = audience();
        long booking = buySeats(seoyeon, 2);
        report(seoyeon, "PERFORMANCE_DELAY");
        String day = LocalDate.now().minusDays(3).toString();
        moveTo(saturday, day);
        enter(booking, saturday, 1);
        gatewayRefunds();
        Browser admin = admin();

        assertThat(admin.send("GET", path("delay"), null, 200).get("tickets").asInt()).isEqualTo(1);
        JsonNode result = admin.send("POST", path("delay"), Map.of("actualStart", day + "T19:45:00+09:00"), 200);

        assertThat(result.get("refundAmount").asLong()).isEqualTo(5_000);
        assertThat(linesOf(history(seoyeon, booking))).containsExactly("PAYMENT 100000", "DELAY_REFUND 5000");
        awaitNotices("DELAY_REFUNDED", 1);
        awaitNotices("REPORT_RESOLVED", 1);
        assertHandedOver(admin, "공연 지연 대신 처리 — 새벽의 끝 · ");
    }

    @Test
    @DisplayName("출연자 변경을 대신 알리면 산 표에 권리가 생기고, 이력에는 관리자가 바꾼 것으로 남는다")
    void performerChange() throws Exception {
        junghoon.send("PUT", eventPath + "/schedule/sessions/" + saturday + "/performers", Map.of("performers", "김배우 · 박배우"), 200);
        openSales();
        Browser seoyeon = audience();
        buySeats(seoyeon, 1);
        report(seoyeon, "PERFORMER_CHANGE");
        Browser admin = admin();

        assertThat(admin.send("GET", path("performer-change"), null, 200).get("bookers").asInt()).isEqualTo(1);
        admin.send("POST", path("performer-change"), Map.of("description", "주연 김배우 → 이배우", "performers", "이배우 · 박배우"), 200);

        awaitNotices("PERFORMER_CHANGED", 1);
        assertThat(jdbcTemplate.queryForList("""
                SELECT changed_by_nickname FROM event_change_history WHERE event_id = ? AND target = 'SESSION_PERFORMERS' AND session_id = ?
                    AND changed_by_staff_account_id IS NULL AND notice_sent""", String.class, eventId, saturday)).containsExactly("관리자");
        assertHandedOver(admin, "출연자 변경 대신 알림 — 새벽의 끝 · ");
        assertThat(codeOf(junghoon.send("POST", path("performer-change"), Map.of("description", "바꿈"), 401))).isNotBlank();
    }

    private void assertHandedOver(Browser admin, String summary) throws Exception {
        assertThat(jdbcTemplate.queryForObject("SELECT summary FROM admin_operation_record WHERE target_kind = 'EVENT' AND target_id = ?",
                String.class, eventId)).startsWith(summary);
        assertThat(operations()).as("주최자가 한 조작이 아니다").noneMatch(operation -> operation.contains("지연") || operation.contains("출연자"));
        List<String> mails = jdbcTemplate.queryForList("""
                SELECT channel FROM notification_send_record WHERE kind = 'HANDLED_BY_ADMIN_ON_BEHALF'""", String.class);
        assertThat(mails).isNotEmpty();
        admin.send("GET", "/api/admin/events/" + eventId + "/reports", null, 404);
    }

    private void report(Browser audience, String reason) throws Exception {
        String publicAddress = jdbcTemplate.queryForObject("SELECT public_address FROM event WHERE id = ?", String.class, eventId);
        audience.send("POST", "/api/audience/events/" + publicAddress + "/reports", Map.of("reason", reason), 204);
    }

    private String path(String action) {
        return "/api/admin/events/" + eventId + "/sessions/" + saturday + "/" + action;
    }
}
