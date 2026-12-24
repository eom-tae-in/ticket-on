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

/** 출연자 변경 알림부터 관객의 취소와 하루 포기까지 돌린다(#103). Docker가 없는 환경에서는 건너뛴다. */
@DisplayName("출연자 변경 알림 (진짜 PostgreSQL · 실제 서버)")
class PerformerChangeIntegrationTest extends EventChangeTestSupport {

    @Container
    @ServiceConnection
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    @Test
    @DisplayName("알리기 전에 산 표만 이틀 전에도 공제 없이 취소하고 10%를 배상받는다. 2일권은 그날만 포기하고, 출연 칸과 이력이 바뀐다")
    void announced() throws Exception {
        long bundle = sellBundle();
        junghoon.send("PUT", eventPath + "/schedule/sessions/" + saturday + "/performers", Map.of("performers", "김배우 · 박배우"), 200);
        openSales();
        Browser seoyeon = audience();
        Browser dohyun = audience();
        long before = buySeats(seoyeon, 2);
        long bundled = buyBundle(dohyun, bundle, 1);

        JsonNode preview = junghoon.send("GET", path(), null, 200);
        assertThat(preview.get("performers").asString()).isEqualTo("김배우 · 박배우");
        assertThat(preview.get("bookers").asInt()).isEqualTo(2);
        assertThat(preview.get("tickets").asInt()).isEqualTo(3);
        assertThat(preview.get("bundleTickets").asInt()).isEqualTo(1);
        assertThat(codeOf(junghoon.send("POST", path(), Map.of("description", "주연 김배우 → 이배우"), 409))).isEqualTo("CHANGED_PERFORMERS_REQUIRED");
        assertThat(count("SELECT count(*) FROM performer_change WHERE event_id = ?")).isZero();

        JsonNode result = junghoon.send("POST", path(), changed(), 200);

        assertThat(result.get("bookers").asInt()).isEqualTo(2);
        assertThat(jdbcTemplate.queryForObject("SELECT performers FROM event_session WHERE id = ?", String.class, saturday))
                .isEqualTo("이배우 · 박배우");
        assertThat(jdbcTemplate.queryForList("""
                SELECT notice_sent FROM event_change_history WHERE event_id = ? AND target = 'SESSION_PERFORMERS' AND session_id = ?
                ORDER BY id""", Boolean.class, eventId, saturday)).containsExactly(false, true);
        assertThat(operations().getFirst()).isEqualTo("출연자 변경 알림: 5월 8일(토) 19:00 (주연 김배우 → 이배우)");
        awaitNotices("PERFORMER_CHANGED", 2);
        assertThat(notices("PERFORMER_CHANGED")).allMatch(body -> body.contains("주연 김배우 → 이배우"))
                .anyMatch(body -> body.contains("공제 없이 취소하실 수 있고") && body.contains("/cancel"))
                .anyMatch(body -> body.contains("묶음권은 이 날만 포기하실 수 있습니다"));

        Browser haneul = audience();
        long after = buyStanding(haneul, saturday, 1);
        moveTo(saturday, LocalDate.now().plusDays(2).toString());
        gatewayRefunds();
        JsonNode knew = choicesOf(haneul).getFirst();
        assertThat(knew.get("performerChanges").size()).as("알고 산 사람").isZero();
        assertThat(knew.get("tickets").get(0).get("compensation").asLong()).isZero();

        JsonNode choice = choicesOf(seoyeon).getFirst();
        assertThat(choice.get("performerChanges").valueStream().map(JsonNode::asString)).containsExactly("주연 김배우 → 이배우");
        JsonNode refund = choice.get("tickets").get(0);
        assertThat(refund.get("deductionRate").asInt()).isZero();
        assertThat(refund.get("compensation").asLong()).isEqualTo(5_000);
        JsonNode cancelled = seoyeon.send("POST", cancellationPath(), Map.of("choices",
                List.of(Map.of("ticketId", choice.get("ticketId").asLong(), "count", 1)), "expectedReturnAmount", 55_000), 200);
        assertThat(cancelled.get("bookings").get(0).get("compensation").asLong()).isEqualTo(5_000);
        assertThat(linesOf(history(seoyeon, before))).containsExactly("PAYMENT 100000", "REFUND 50000", "COMPENSATION 5000");
        assertThat(linesOf(history(haneul, after))).containsExactly("PAYMENT 30000");
        assertThat(jdbcTemplate.queryForObject("""
                SELECT compensated_on_cancel FROM ticket WHERE parent_kind = 'BOOKING' AND parent_id = ?""", Boolean.class, bundled)).isFalse();
    }

    @Test
    @DisplayName("시작한 회차이거나 소유자가 아니거나 내용이 비었으면 보내지 않는다")
    void refused() throws Exception {
        openSales();
        junghoon.send("POST", path(), Map.of("description", "   "), 400);
        moveTo(saturday, LocalDate.now().minusDays(1).toString());
        assertThat(codeOf(junghoon.send("POST", path(), changed(), 409))).isEqualTo("PERFORMER_CHANGE_CLOSED");
        handOverOwnership();
        assertThat(codeOf(junghoon.send("GET", sessionPath(sunday, "performer-change"), null, 403))).isEqualTo("OWNER_ONLY_ACTION");
        assertThat(count("SELECT count(*) FROM performer_change WHERE event_id = ?")).isZero();
    }

    private String path() {
        return sessionPath(saturday, "performer-change");
    }

    private static Map<String, Object> changed() {
        return Map.of("description", "주연 김배우 → 이배우", "performers", "이배우 · 박배우");
    }

    private List<JsonNode> choicesOf(Browser audience) throws Exception {
        return audience.send("GET", cancellationPath(), null, 200).get("bookings").get(0).get("choices").valueStream().toList();
    }

    private String cancellationPath() {
        return "/api/audience/events/" + jdbcTemplate.queryForObject("SELECT public_address FROM event WHERE id = ?", String.class, eventId)
                + "/cancellation";
    }
}
