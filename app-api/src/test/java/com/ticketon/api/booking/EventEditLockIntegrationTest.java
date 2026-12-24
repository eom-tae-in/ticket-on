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

/** 판매 중 수정 범위(#64, #65)를 서버 전체와 진짜 PostgreSQL로 본다 — 박정훈이 표를 판 뒤 행사를 고친다. */
@DisplayName("티켓이 걸린 좌석 · 회차 · 구역과 상태별 설정 잠금 (진짜 PostgreSQL)")
class EventEditLockIntegrationTest extends BoughtTicketsTestSupport {

    @Container
    @ServiceConnection
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    private static final Map<String, Object> ELSEWHERE = Map.of("x", 40, "y", 30);

    /** 표준보다 관객에게 유리한 취소 규정 — 그래도 예매가 열린 뒤에는 바꾸지 못한다. */
    private static final Map<String, Object> CHANGED_CANCELLATION_POLICY = Map.of("visibility", "PUBLIC", "bookingCloseLeadMinutes", 60,
            "checkinOpenLeadMinutes", 60, "maxSeatsPerSelection", 4, "sessionChoice", "NONE", "reentryAllowed", false,
            "cancellationFeeTiers", List.of(Map.of("fromDaysBefore", 1, "deductionRatePercent", 0),
                    Map.of("fromDaysBefore", 0, "deductionRatePercent", 10)));

    private void refuse(String method, String path, Object body, String code) throws Exception {
        assertThat(junghoon.send(method, eventPath + path, body, 409).get("code").asString()).isEqualTo(code);
    }

    private long firstFloor() {
        return count("SELECT id FROM event_block WHERE event_id = ?");
    }

    private void buyFirstSeat() throws Exception {
        openSales();
        Browser seoyeon = audience();
        buy(seoyeon, holdSeats(seoyeon, 1));
    }

    private void inviteToFirstSeat() throws Exception {
        List<Long> pressSeat = seats.subList(0, 1);
        junghoon.send("PUT", eventPath + "/staff-seats/exclusion", Map.of("seatIds", pressSeat, "excluded", true), 200);
        jdbcTemplate.update("UPDATE event SET status = 'AWAITING_OPEN', booking_opens_at = now() + interval '7 days' WHERE id = ?", eventId);
        junghoon.send("POST", eventPath + "/invitations", Map.of("kind", "GROUP", "sessionIds", List.of(saturday), "delivery", "COPY_LINK",
                "confirmed", true, "guests", List.of(Map.of("recipient", "기자석", "seatIds", pressSeat))), 201);
    }

    /** 이 회차의 시작을 지금부터 이만큼 뒤로 옮긴다. */
    private void startsAfter(long sessionId, String interval) {
        jdbcTemplate.update("""
                UPDATE event_date SET calendar_date = ((now() + CAST(? AS interval)) AT TIME ZONE 'Asia/Seoul')::date
                WHERE id = (SELECT date_id FROM event_session WHERE id = ?)""", interval, sessionId);
    }

    private Map<String, Object> basicInformation(String title) {
        return Map.of("title", title, "type", "PERFORMANCE", "categoryName", "연극", "introduction", "극단 새벽의 신작입니다.",
                "venueName", "새벽 소극장", "venueAddress", "서울특별시 종로구 대학로 1");
    }

    @Test
    @DisplayName("팔린 좌석이 있는 블록은 옮기거나 돌리거나 지우지 못하고, 그 좌석의 구역 · 속성을 바꾸거나 끄지 못한다. 도면은 그대로다")
    void soldSeat() throws Exception {
        buyFirstSeat();
        List<Long> sold = seats.subList(0, 1);

        refuse("PUT", "/blocks/" + firstFloor() + "/position", ELSEWHERE, "TAKEN_SEAT_NOT_CHANGEABLE");
        refuse("PUT", "/blocks/" + firstFloor() + "/angle", Map.of("degrees", 15), "TAKEN_SEAT_NOT_CHANGEABLE");
        refuse("DELETE", "/blocks/" + firstFloor(), null, "TAKEN_INVENTORY_NOT_REMOVABLE");
        refuse("PUT", "/seats/activation", Map.of("seatIds", sold, "active", false), "TAKEN_SEAT_NOT_CHANGEABLE");
        refuse("PUT", "/seats/attribute", Map.of("seatIds", sold, "attribute", "WHEELCHAIR"), "TAKEN_SEAT_NOT_CHANGEABLE");
        refuse("DELETE", "/zones/" + reserved, null, "TAKEN_SEAT_NOT_CHANGEABLE");

        assertThat(jdbcTemplate.queryForMap("SELECT zone_id, attribute, active FROM event_seat WHERE id = ?", sold.getFirst()))
                .containsEntry("zone_id", reserved).containsEntry("attribute", "GENERAL").containsEntry("active", true);
    }

    @Test
    @DisplayName("티켓이 없는 좌석은 판매 중에도 고친다 — 팔린 좌석까지 함께 골라도 그 좌석이 바뀌지 않으면 막지 않는다. 새 블록도 더한다")
    void otherSeats() throws Exception {
        buyFirstSeat();
        long balcony = junghoon.send("POST", eventPath + "/zones", Map.of("kind", "DESIGNATED", "name", "S석", "color", "#3366FF",
                "basePrice", 40_000), 201).get("zoneId").asLong();

        junghoon.send("PUT", eventPath + "/seats/zone", Map.of("seatIds", seats.subList(1, 3), "zoneId", balcony), 200);
        junghoon.send("PUT", eventPath + "/seats/zone", Map.of("seatIds", seats, "zoneId", reserved), 200);
        junghoon.send("PUT", eventPath + "/seats/activation", Map.of("seatIds", seats.subList(7, 8), "active", false), 200);
        junghoon.send("DELETE", eventPath + "/zones/" + balcony, null, 204);
        junghoon.send("POST", eventPath + "/blocks", Map.of("name", "2층", "rows", 1, "columns", 2), 201);
    }

    @Test
    @DisplayName("결제 중인 좌석도 지킨다 — 선점이 걸린 동안에는 블록을 옮기지 못한다")
    void heldSeat() throws Exception {
        openSales();
        holdSeats(audience(), 1);

        refuse("PUT", "/blocks/" + firstFloor() + "/position", ELSEWHERE, "TAKEN_SEAT_NOT_CHANGEABLE");
    }

    @Test
    @DisplayName("표가 팔린 회차는 지우거나 시간을 바꾸지 못하고, 다른 회차는 바꾸고 지운다. 비어 있던 종료 시각은 표가 팔린 회차에도 채운다")
    void soldSession() throws Exception {
        buyFirstSeat();
        String saturdayTime = "/schedule/sessions/" + saturday + "/date-time";

        refuse("DELETE", "/schedule/sessions/" + saturday, null, "TAKEN_INVENTORY_NOT_REMOVABLE");
        refuse("PUT", saturdayTime, Map.of("date", "2027-05-08", "startTime", "20:00", "endTime", "22:00"), "TAKEN_SESSION_TIME_NOT_CHANGEABLE");
        refuse("PUT", saturdayTime, Map.of("date", "2027-05-10", "startTime", "19:00", "endTime", "21:00"), "TAKEN_SESSION_TIME_NOT_CHANGEABLE");

        jdbcTemplate.update("UPDATE event_session SET end_time = NULL WHERE id = ?", saturday);
        junghoon.send("PUT", eventPath + saturdayTime, Map.of("date", "2027-05-08", "startTime", "19:00", "endTime", "21:30"), 200);

        junghoon.send("PUT", eventPath + "/schedule/sessions/" + sunday + "/date-time",
                Map.of("date", "2027-05-10", "startTime", "18:00", "endTime", "20:00"), 200);
        junghoon.send("DELETE", eventPath + "/schedule/sessions/" + sunday, null, 204);
    }

    @Test
    @DisplayName("수량형 구역 — 표가 팔리면 지우지 못하고 정원은 늘리기만 한다")
    void soldStanding() throws Exception {
        openSales();
        Browser seoyeon = audience();
        long hold = start(seoyeon, saturday).get("holdId").asLong();
        chooseStanding(seoyeon, hold, 2, 200);
        buy(seoyeon, hold);

        refuse("DELETE", "/zones/" + standing, null, "TAKEN_INVENTORY_NOT_REMOVABLE");
        Map<String, Object> zone = new HashMap<>(Map.of("name", "스탠딩", "color", "#30A46C", "basePrice", 30_000));
        zone.put("capacity", 2);
        refuse("PUT", "/zones/" + standing, zone, "CAPACITY_ONLY_INCREASES_AFTER_BOOKING_OPENED");
        zone.put("capacity", 5);
        junghoon.send("PUT", eventPath + "/zones/" + standing, zone, 200);
    }

    @Test
    @DisplayName("판매 대기에도 초대권이 나간 좌석 · 회차는 잠긴다. 초대권을 회수하면 회차를 지울 수 있고 회수된 티켓은 원래 회차를 그대로 가리킨다")
    void invitedBeforeOpen() throws Exception {
        inviteToFirstSeat();
        refuse("PUT", "/blocks/" + firstFloor() + "/position", ELSEWHERE, "TAKEN_SEAT_NOT_CHANGEABLE");
        refuse("DELETE", "/schedule/sessions/" + saturday, null, "TAKEN_INVENTORY_NOT_REMOVABLE");

        long invitation = count("SELECT id FROM invitation WHERE event_id = ?");
        junghoon.send("POST", eventPath + "/invitations/" + invitation + "/recall", Map.of(), 204);

        junghoon.send("DELETE", eventPath + "/schedule/sessions/" + saturday, null, 204);
        assertThat(count("SELECT ts.session_id FROM ticket t JOIN ticket_session ts ON ts.ticket_id = t.id WHERE t.event_id = ?"))
                .isEqualTo(saturday);
        JsonNode recalled = junghoon.send("GET", eventPath + "/invitations", null, 200);
        assertThat(recalled.toString()).contains("2027-05-08");
    }

    @Test
    @DisplayName("오픈 시각이 지났으면 상태 전환 작업이 돌기 전이라도 판매 중의 규칙으로 막고, 고칠 수 있는 것을 저장하면 상태도 함께 옮긴다")
    void openedAMomentAgo() throws Exception {
        jdbcTemplate.update("UPDATE event SET status = 'AWAITING_OPEN', booking_opens_at = now() - interval '10 seconds' WHERE id = ?", eventId);

        refuse("PUT", "/booking-settings", CHANGED_CANCELLATION_POLICY, "EDIT_LOCKED_AFTER_BOOKING_OPENED");
        junghoon.send("PUT", eventPath + "/basic-information", basicInformation("새벽의 끝 (앙코르)"), 200);

        assertThat(jdbcTemplate.queryForObject("SELECT status FROM event WHERE id = ?", String.class, eventId)).isEqualTo("ON_SALE");
    }

    @Test
    @DisplayName("마지막 회차의 예매가 끝났으면 제목은 막고 입구와 검표 계정은 고친다. 행사가 끝나면 입구도 막는다")
    void afterSalesClosed() throws Exception {
        openSales();
        long gate = junghoon.send("POST", eventPath + "/entrances", Map.of("name", "정문"), 201).get("entranceId").asLong();
        jdbcTemplate.update("UPDATE event_session SET start_time = '00:00', end_time = NULL WHERE event_id = ?", eventId);
        startsAfter(saturday, "-1 day");
        startsAfter(sunday, "0 days");

        refuse("PUT", "/basic-information", basicInformation("새벽의 끝 (앙코르)"), "EDIT_LOCKED_AFTER_SALES_CLOSED");
        junghoon.send("PUT", eventPath + "/entrances/" + gate, Map.of("name", "동문"), 200);
        junghoon.send("POST", eventPath + "/checkin-account", null, 201);

        jdbcTemplate.update("UPDATE event_session SET end_time = '00:01' WHERE event_id = ?", eventId);
        startsAfter(sunday, "-2 days");
        startsAfter(saturday, "-3 days");
        refuse("PUT", "/entrances/" + gate, Map.of("name", "서문"), "EDIT_LOCKED_FOR_PAST_EVENT");
    }

    @Test
    @DisplayName("회차 시간은 회차마다 시작 1주일 전에 잠긴다 — 6일 남은 회차는 막고 9일 남은 회차는 바꾼다")
    void sessionTimeLocksOneWeekBefore() throws Exception {
        openSales();
        startsAfter(saturday, "6 days");
        startsAfter(sunday, "9 days");
        JsonNode dates = junghoon.send("GET", eventPath + "/schedule", null, 200).get("dates");

        refuse("PUT", "/schedule/sessions/" + saturday + "/date-time", Map.of("date", dates.get(0).get("date").asString(), "startTime", "20:00",
                "endTime", "22:00"), "SESSION_TIME_EDIT_LOCKED");
        junghoon.send("PUT", eventPath + "/schedule/sessions/" + sunday + "/date-time", Map.of("date", dates.get(1).get("date").asString(),
                "startTime", "20:00", "endTime", "22:00"), 200);
    }
}
