package com.ticketon.api.checkin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.net.http.HttpResponse;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;

/** 스캔이 판정대로 입장을 남기는지(#91 완료 조건). Docker가 없는 환경에서는 건너뛴다. */
@DisplayName("QR 스캔 (진짜 PostgreSQL · 실제 서버)")
class TicketScanIntegrationTest extends CheckinTestSupport {

    @Container
    @ServiceConnection
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    @Test
    @DisplayName("정상 스캔은 그 기기의 입구로 한 번 기록된다. 다른 입구에서 다시 찍으면 경고하고, 그래도 들여보내면 강제 통과로 남는다")
    void recordsEntry() throws Exception {
        String qr = buySaturdaySeats(1).getFirst();
        JsonNode account = issueAccount();
        CLOCK.moveTo(SATURDAY_DOORS);
        Browser main = tablet(account, mainGate);
        Browser side = tablet(account, sideGate);

        JsonNode admitted = scan(main, qr, false);
        assertThat(admitted.get("result").asString()).isEqualTo("ADMITTED");
        assertThat(admitted.get("headline").asString()).isEqualTo("1열 1번");
        assertThat(admitted.get("detail").asString()).isEqualTo("R석 · 5/8 19:00");
        assertThat(admitted.toString()).doesNotContain("김서연", "010");

        CLOCK.moveTo(LocalDateTime.of(2027, 5, 8, 18, 40));
        JsonNode warned = scan(side, qr, false);
        assertThat(warned.get("signal").asString()).isEqualTo("WARNING");
        assertThat(warned.get("message").asString()).isEqualTo("최초 입장 18:30 · 정문");
        assertThat(warned.get("canForce").asBoolean()).isTrue();
        assertThat(entries()).hasSize(1);

        assertThat(scan(side, qr, true).get("result").asString()).isEqualTo("ADMITTED");

        assertThat(entries()).extracting(entry -> entry.get("entrance_id"), entry -> entry.get("method"), entry -> entry.get("forced"),
                entry -> entry.get("session_id")).containsExactly(tuple(mainGate, "QR", false, saturday),
                tuple(sideGate, "QR", true, saturday));
    }

    @Test
    @DisplayName("두 입구에서 같은 QR을 같은 순간에 찍어도 한쪽만 통과한다")
    void sameQrAtOnce() throws Exception {
        String qr = buySaturdaySeats(1).getFirst();
        JsonNode account = issueAccount();
        CLOCK.moveTo(SATURDAY_DOORS);
        Browser main = tablet(account, mainGate);
        Browser side = tablet(account, sideGate);
        Map<String, Object> scan = Map.of("qrText", qr, "force", false);

        List<HttpResponse<String>> answers = atOnce(() -> main.exchange("POST", SCANS, scan), () -> side.exchange("POST", SCANS, scan));

        assertThat(answers).extracting(answer -> jsonMapper.readTree(answer.body()).get("result").asString())
                .containsExactlyInAnyOrder("ADMITTED", "ALREADY_ENTERED");
        assertThat(entries()).hasSize(1);
    }

    @Test
    @DisplayName("재입장을 켠 행사는 두 번째 스캔도 통과하고 입장 기록이 하나 더 남는다. 운영진 로그인으로 찍어도 같다")
    void reentry() throws Exception {
        String qr = buySaturdaySeats(1).getFirst();
        jdbcTemplate.update("UPDATE event SET reentry = 'ALLOWED' WHERE id = ?", eventId);
        CLOCK.moveTo(SATURDAY_DOORS);
        openAsStaff(junghoon, mainGate);

        scan(junghoon, qr, false);
        JsonNode second = scan(junghoon, qr, false);

        assertThat(second.get("title").asString()).isEqualTo("두 번째 입장");
        assertThat(entries()).hasSize(2).allMatch(entry -> entry.get("forced").equals(false));
    }

    @Test
    @DisplayName("재발행 전 QR, 취소된 티켓, 모르는 QR, 다른 행사의 QR은 기록 없이 막는다")
    void blocked() throws Exception {
        List<String> qrs = buySaturdaySeats(2);
        String reissued = "R".repeat(32);
        jdbcTemplate.update("""
                INSERT INTO ticket_previous_qr_key (qr_key, ticket_id, replaced_at)
                SELECT ?, id, now() FROM ticket WHERE qr_key = ?""", reissued, qrs.get(0));
        jdbcTemplate.update("UPDATE ticket SET cancelled_at = now(), cancellation_reason = 'AUDIENCE_CANCELLATION' WHERE qr_key = ?", qrs.get(1));
        CLOCK.moveTo(SATURDAY_DOORS);
        Browser tablet = tablet(issueAccount(), mainGate);

        assertThat(resultOf(tablet, reissued)).isEqualTo("REISSUED_QR");
        assertThat(resultOf(tablet, qrs.get(1))).isEqualTo("CANCELLED_TICKET");
        assertThat(resultOf(tablet, "U".repeat(32))).isEqualTo("UNKNOWN_QR");
        assertThat(resultOf(tablet, "https://example.com/menu")).isEqualTo("UNKNOWN_QR");

        CLOCK.moveTo(BOOKING_DAY);
        createPlay();
        addGates();
        Browser otherEvent = tablet(issueAccount(), mainGate);
        CLOCK.moveTo(SATURDAY_DOORS);
        assertThat(resultOf(otherEvent, qrs.get(0))).isEqualTo("WRONG_EVENT");
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM entry_record WHERE ticket_id IN (SELECT id FROM ticket WHERE qr_key IN (?, ?))",
                Long.class, qrs.get(0), qrs.get(1))).isZero();
    }

    @Test
    @DisplayName("입구를 고르지 않으면 찍을 수 없다")
    void entranceFirst() throws Exception {
        Browser tablet = new Browser();
        logIn(tablet, issueAccount(), 204);

        assertThat(tablet.send("POST", SCANS, Map.of("qrText", "U".repeat(32), "force", false), 409).get("code").asString())
                .isEqualTo("CHECKIN_ENTRANCE_NOT_CHOSEN");
    }

    private static String resultOf(Browser tablet, String qr) throws Exception {
        return scan(tablet, qr, false).get("result").asString();
    }
}
