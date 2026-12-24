package com.ticketon.api.eventchange;

import static org.assertj.core.api.Assertions.assertThat;

import com.ticketon.application.eventchange.port.out.OrganizerCancellationRepository;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;

/** 불가항력으로 보류한 배상을 관리자가 정한다(#101). Docker가 없는 환경에서는 건너뛴다. */
@DisplayName("불가항력 확인 (진짜 PostgreSQL · 실제 서버)")
class ForceMajeureReviewIntegrationTest extends EventChangeTestSupport {

    @Container
    @ServiceConnection
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    @Autowired
    private OrganizerCancellationRepository cancellationRepository;

    @Test
    @DisplayName("인정하면 배상이 없다 — 내역은 환불까지이고, 예매자마다 메일 하나와 주최자 메일이 간다")
    void exempted() throws Exception {
        Browser seoyeon = audience();
        openSales();
        long seats = buySeats(seoyeon, 2);
        long standing = buyStanding(seoyeon, saturday, 1);
        gatewayRefunds();
        junghoon.send("POST", sessionPath(saturday, "cancellation"), forceMajeure(), 200);
        assertThat(cancellationRepository.existsAwaitingDecision(eventId)).as("미확정 배상 있음").isTrue();

        Browser admin = admin();
        JsonNode work = workOf(admin);
        assertThat(work.get("title").asString()).isEqualTo("새벽의 끝 · 회차 취소");
        assertThat(work.get("dueDate").isNull()).isFalse();
        String review = reviewPath(work);
        JsonNode asked = admin.send("GET", review, null, 200);
        assertThat(asked.get("bookers").asInt()).isEqualTo(1);
        assertThat(asked.get("refundAmount").asLong()).isEqualTo(130_000);
        assertThat(asked.get("heldAmount").asLong()).isEqualTo(13_000);
        assertThat(asked.get("explanation").asString()).startsWith("태풍 경보로");
        assertThat(asked.get("sessions").size()).isEqualTo(1);
        assertThat(asked.get("decision").asString()).isEqualTo("AWAITING");

        admin.send("POST", review + "/exemption", null, 204);

        assertThat(cancellationRepository.existsAwaitingDecision(eventId)).isFalse();
        assertThat(linesOf(history(seoyeon, seats))).containsExactly("PAYMENT 100000", "REFUND 100000");
        assertThat(history(seoyeon, standing).get("heldCompensation").asLong()).isZero();
        awaitNotices("FORCE_MAJEURE_COMPENSATION_DECIDED", 1);
        assertThat(notices("FORCE_MAJEURE_COMPENSATION_DECIDED").getFirst()).contains("배상은 없습니다");
        assertThat(jdbcTemplate.queryForObject("""
                SELECT count(*) FROM notification_send_record WHERE kind = 'FORCE_MAJEURE_REVIEW_DECIDED'""", Long.class)).isPositive();
        assertThat(operationOf(work)).isEqualTo("배상 면제 — 새벽의 끝 · 5월 8일(토) 19:00 회차 취소 · 13,000원");
        assertThat(workOf(admin)).isNull();
        assertThat(admin.send("GET", review, null, 200).get("decision").asString()).isEqualTo("EXEMPTED");
        assertThat(codeOf(admin.send("POST", review + "/payment", null, 409))).isEqualTo("COMPENSATION_ALREADY_DECIDED");
    }

    @Test
    @DisplayName("인정하지 않으면 배상한다 — 취소된 티켓과 유효한 2일권의 그날 몫 모두 내역에 배상 한 줄이 생긴다")
    void paid() throws Exception {
        long bundle = sellBundle();
        openSales();
        Browser seoyeon = audience();
        Browser dohyun = audience();
        long seats = buySeats(seoyeon, 2);
        long bundled = buyBundle(dohyun, bundle, 1);
        gatewayRefunds();
        junghoon.send("POST", sessionPath(saturday, "cancellation"), forceMajeure(), 200);
        Browser admin = admin();
        JsonNode work = workOf(admin);

        admin.send("POST", reviewPath(work) + "/payment", null, 204);

        assertThat(linesOf(history(seoyeon, seats))).containsExactly("PAYMENT 100000", "REFUND 100000", "COMPENSATION 10000");
        assertThat(linesOf(history(dohyun, bundled))).containsExactly("PAYMENT 54000", "REFUND 27000", "COMPENSATION 2700");
        assertThat(history(dohyun, bundled).get("heldCompensation").asLong()).isZero();
        awaitNotices("FORCE_MAJEURE_COMPENSATION_DECIDED", 2);
        assertThat(notices("FORCE_MAJEURE_COMPENSATION_DECIDED")).anyMatch(body -> body.contains("배상 금액: 10,000원"))
                .anyMatch(body -> body.contains("배상 금액: 2,700원"));
        assertThat(operationOf(work)).startsWith("배상 지급 — ").endsWith("12,700원");
        assertThat(codeOf(admin.send("GET", "/api/admin/force-majeure-reviews/999999999", null, 404))).isEqualTo("CANCELLATION_NOT_FOUND");
    }

    private JsonNode workOf(Browser admin) throws Exception {
        List<Long> ofEvent = jdbcTemplate.queryForList("SELECT id FROM organizer_cancellation WHERE event_id = ?", Long.class, eventId);
        return admin.send("GET", "/api/admin/work-queue", null, 200).get("items").valueStream()
                .filter(item -> item.get("kind").asString().equals("FORCE_MAJEURE_REVIEW") && ofEvent.contains(item.get("targetId").asLong()))
                .findFirst().orElse(null);
    }

    private static String reviewPath(JsonNode work) {
        return "/api/admin/force-majeure-reviews/" + work.get("targetId").asLong();
    }

    private String operationOf(JsonNode work) {
        return jdbcTemplate.queryForObject("""
                SELECT summary FROM admin_operation_record WHERE target_kind = 'ORGANIZER_CANCELLATION' AND target_id = ?""", String.class,
                work.get("targetId").asLong());
    }
}
