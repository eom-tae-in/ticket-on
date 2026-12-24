package com.ticketon.api.booking;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;

/** 관계자석(#55)을 서버 전체와 진짜 PostgreSQL로 본다 — 박정훈이 음향 콘솔 자리와 기자석을 빼고, 관객은 그 자리를 잡지 못한다. */
@DisplayName("관계자석 — 판매 제외 좌석과 관계자 확보 수 (진짜 PostgreSQL)")
class StaffSeatIntegrationTest extends SeatHoldTestSupport {

    @Container
    @ServiceConnection
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    private JsonNode exclude(List<Long> seatIds, boolean excluded, List<Long> sessionIds, int expectedStatus) throws Exception {
        Map<String, Object> request = new HashMap<>(Map.of("seatIds", seatIds, "excluded", excluded));
        request.put("sessionIds", sessionIds);
        return junghoon.send("PUT", eventPath + "/staff-seats/exclusion", request, expectedStatus);
    }

    private JsonNode reserve(int count, List<Long> sessionIds, int expectedStatus) throws Exception {
        Map<String, Object> request = new HashMap<>(Map.of("zoneId", standing, "count", count));
        request.put("sessionIds", sessionIds);
        return junghoon.send("PUT", eventPath + "/staff-seats/reservation", request, expectedStatus);
    }

    private static List<Long> ids(JsonNode array) {
        return array.valueStream().map(JsonNode::asLong).toList();
    }

    private long operations() {
        return count("SELECT count(*) FROM staff_operation_record WHERE target_id = ? AND summary LIKE '판매 제외%'");
    }

    @Test
    @DisplayName("전 회차에서 뺀 좌석은 회차마다 빠지고, 한 회차만 풀면 그 회차만 돌아온다. 같은 요청을 또 보내면 기록이 늘지 않는다")
    void allSessionsThenOne() throws Exception {
        List<Long> console = seats.subList(0, 2);

        JsonNode all = exclude(console, true, null, 200);
        assertThat(all.get("sessions").valueStream().map(session -> ids(session.get("excludedSeatIds")))).containsExactly(console, console);
        assertThat(all.get("sessions").get(0).get("startTime").asString()).isEqualTo("19:00");
        exclude(console, true, null, 200);
        assertThat(operations()).isEqualTo(1);

        exclude(console, false, List.of(sunday), 200);
        JsonNode now = junghoon.send("GET", eventPath + "/staff-seats", null, 200);
        assertThat(ids(now.get("sessions").get(0).get("excludedSeatIds"))).isEqualTo(console);
        assertThat(ids(now.get("sessions").get(1).get("excludedSeatIds"))).isEmpty();
    }

    @Test
    @DisplayName("뺀 좌석은 관객이 고르지 못하고, 관객이 고른 좌석은 한 회차 때문에 전 회차에서 빠지지 않는다")
    void audienceAndStaffSeats() throws Exception {
        openSales();
        exclude(seats.subList(0, 1), true, null, 200);
        Browser seoyeon = audience();
        long hold = start(seoyeon, saturday).get("holdId").asLong();
        assertThat(seoyeon.send("PUT", seatPath(hold, seats.get(0)), null, 409).get("code").asString()).isEqualTo("SEAT_NOT_FOR_SALE");
        seoyeon.send("PUT", seatPath(hold, seats.get(1)), null, 200);

        assertThat(exclude(seats.subList(1, 3), true, null, 409).get("code").asString()).isEqualTo("HELD_SEAT_NOT_EXCLUDABLE");
        JsonNode now = junghoon.send("GET", eventPath + "/staff-seats", null, 200);
        assertThat(ids(now.get("sessions").get(0).get("excludedSeatIds"))).containsExactly(seats.get(0));
        assertThat(ids(now.get("sessions").get(0).get("notExcludableSeatIds"))).containsExactly(seats.get(1));
        exclude(seats.subList(1, 3), true, List.of(sunday), 200);
    }

    @Test
    @DisplayName("수량형은 확보한 만큼 관객이 살 수 있는 자리가 줄고, 남은 자리보다 많이는 확보하지 못한다")
    void reservation() throws Exception {
        openSales();
        assertThat(reserve(2, null, 200).get("sessions").get(0).get("quantityZones").get(0).get("remaining").asInt()).isEqualTo(1);
        Browser seoyeon = audience();
        long hold = start(seoyeon, saturday).get("holdId").asLong();
        chooseStanding(seoyeon, hold, 2, 409);
        chooseStanding(seoyeon, hold, 1, 200);

        assertThat(reserve(3, null, 409).get("code").asString()).isEqualTo("STAFF_RESERVATION_EXCEEDS_REMAINING");
        assertThat(reserve(3, List.of(sunday), 200).get("sessions").get(1).get("quantityZones").get(0).get("staffReservedCount").asInt())
                .isEqualTo(3);
        reserve(-1, null, 400);
    }

    @Test
    @DisplayName("끝난 회차는 전 회차에서 빠지고, 콕 집어 고르면 막힌다. 행사에 없는 회차 · 좌석은 404다")
    void finishedSession() throws Exception {
        jdbcTemplate.update("UPDATE event_date SET calendar_date = '2025-05-08' WHERE id = (SELECT date_id FROM event_session WHERE id = ?)",
                saturday);

        assertThat(exclude(seats.subList(0, 1), true, null, 200).get("sessions").size()).isEqualTo(1);
        assertThat(count("SELECT count(*) FROM seat_stock WHERE event_id = ? AND status = 'EXCLUDED'")).isEqualTo(1);
        assertThat(exclude(seats.subList(0, 1), true, List.of(saturday), 409).get("code").asString())
                .isEqualTo("SESSION_FINISHED_FOR_STAFF_SEATS");
        exclude(seats.subList(0, 1), true, List.of(999_999L), 404);
        exclude(List.of(999_999L), true, null, 404);
        exclude(List.of(), true, null, 400);
    }
}
