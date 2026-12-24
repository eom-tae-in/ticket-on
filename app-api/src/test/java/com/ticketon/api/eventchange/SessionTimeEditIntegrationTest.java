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

/** 표가 팔린 회차의 시간 수정(#105)을 돌린다. Docker가 없는 환경에서는 건너뛴다. */
@DisplayName("회차 시간 수정 (진짜 PostgreSQL · 실제 서버)")
class SessionTimeEditIntegrationTest extends EventChangeTestSupport {

    @Container
    @ServiceConnection
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    @Test
    @DisplayName("열흘 남은 회차의 시간을 바꾸면 이미 산 표에 공제 면제가 붙고 한 사람에 한 번 알린다. 뒤에 산 표와 다른 회차의 표는 그대로다")
    void soldSession() throws Exception {
        openSales();
        Browser seoyeon = audience();
        long before = buySeats(seoyeon, 2);
        long other = buyStanding(audience(), sunday, 1);
        String day = LocalDate.now().plusDays(10).toString();
        moveTo(saturday, day);

        changeTime(day, "20:00", "22:00", 200);

        assertThat(exemptions(before)).containsExactly("SESSION_TIME_CHANGE", "SESSION_TIME_CHANGE");
        assertThat(exemptions(other)).containsOnlyNulls();
        awaitNotices("SESSION_TIME_CHANGED", 1);
        assertThat(notices("SESSION_TIME_CHANGED").getFirst()).contains("19:00~21:00", "20:00~22:00", "좌석과 QR은 그대로입니다",
                "/tickets/events/" + publicAddress + "/cancel");
        assertThat(exemptions(buyStanding(audience(), saturday, 1))).as("바뀐 시간을 알고 산 표").containsOnlyNulls();

        moveTo(saturday, LocalDate.now().plusDays(5).toString());
        JsonNode form = seoyeon.send("GET", "/api/audience/events/" + publicAddress + "/cancellation", null, 200);
        assertThat(form.get("bookings").get(0).get("choices").get(0).get("tickets").get(0).get("deductionRate").asInt()).isZero();
    }

    @Test
    @DisplayName("결제창을 연 사이에 바뀐 사람도 공제 면제를 받고, 완료 알림에서 바뀌었다고 안내받는다")
    void changedWhilePaying() throws Exception {
        openSales();
        Browser seoyeon = audience();
        JsonNode payment = requestPayment(seoyeon, holdSeats(seoyeon, 1), null, 201);

        changeTime("2027-05-08", "20:00", "22:00", 200);
        gatewayApproves();
        approve(seoyeon, payment, 200);

        assertThat(exemptions(count("SELECT id FROM booking WHERE event_id = ?"))).containsExactly("SESSION_TIME_CHANGE");
        awaitNotices("BOOKING_COMPLETED", 1);
        assertThat(notices("BOOKING_COMPLETED").getFirst()).contains("결제하시는 동안 회차 시간이나 장소가 바뀌었습니다");
        assertThat(notices("SESSION_TIME_CHANGED")).isEmpty();
    }

    @Test
    @DisplayName("시작이 1주일 안으로 다가온 회차는 바꾸지 못하고, 표가 없는 회차는 알림 없이 바뀐다")
    void lockedOrUnsold() throws Exception {
        openSales();
        buySeats(audience(), 1);
        junghoon.send("PUT", timePath(sunday), Map.of("date", "2027-05-10", "startTime", "18:00", "endTime", "20:00"), 200);
        String soon = LocalDate.now().plusDays(6).toString();
        moveTo(saturday, soon);

        assertThat(codeOf(changeTime(soon, "20:00", "22:00", 409))).isEqualTo("SESSION_TIME_EDIT_LOCKED");
        assertThat(notices("SESSION_TIME_CHANGED")).isEmpty();
        assertThat(count("SELECT count(*) FROM ticket WHERE event_id = ? AND exempt_session_time_change")).isZero();
    }

    private JsonNode changeTime(String date, String start, String end, int expectedStatus) throws Exception {
        return junghoon.send("PUT", timePath(saturday), Map.of("date", date, "startTime", start, "endTime", end), expectedStatus);
    }

    private String timePath(long sessionId) {
        return eventPath + "/schedule/sessions/" + sessionId + "/date-time";
    }

    private List<String> exemptions(long bookingId) {
        return jdbcTemplate.queryForList("""
                SELECT CASE WHEN exempt_session_time_change THEN 'SESSION_TIME_CHANGE' END FROM ticket
                WHERE parent_kind = 'BOOKING' AND parent_id = ? ORDER BY id""", String.class, bookingId);
    }
}
