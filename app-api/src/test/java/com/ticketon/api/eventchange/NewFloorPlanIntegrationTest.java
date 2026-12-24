package com.ticketon.api.eventchange;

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

/** 배치가 다른 장소로 옮길 때의 새 배치도(#108)와 재배정(#109)을 신청부터 승인까지 돌린다. Docker가 없는 환경에서는 건너뛴다. */
@DisplayName("배치가 다른 장소 변경 (진짜 PostgreSQL · 실제 서버)")
class NewFloorPlanIntegrationTest extends EventChangeTestSupport {

    @Container
    @ServiceConnection
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    @Test
    @DisplayName("승인하면 산 표와 초대권이 새 좌석으로 옮겨지고, 취소된 표는 옛 좌석을 그대로 보여 준다")
    void reassigned() throws Exception {
        junghoon.send("PUT", eventPath + "/staff-seats/exclusion", Map.of("seatIds", seats.subList(6, 8), "excluded", true), 200);
        openSales();
        Browser seoyeon = audience();
        buySeats(seoyeon, 1);
        gatewayRefunds();
        cancelOne(seoyeon);
        Browser minji = audience();
        long booking = buySeats(minji, 2);
        long standingBooking = buyStanding(audience(), saturday, 1);
        junghoon.send("POST", eventPath + "/invitations", Map.of("kind", "GROUP", "sessionIds", List.of(saturday), "guests",
                List.of(Map.of("recipient", "평론가", "seatIds", List.of(seats.get(6)))), "delivery", "COPY_LINK", "confirmed", true), 201);
        assertThat(seatTexts(seoyeon)).contains("1열 1번");
        String oldLabel = seatTexts(seoyeon);

        long draft = startDraft();
        assertThat(startDraft()).as("이어서 그린다").isEqualTo(draft);
        assertThat(junghoon.send("GET", eventPath.substring(0, eventPath.lastIndexOf('/')), null, 200).toString()).doesNotContain("\"eventId\":" + draft);
        drawBlock(draft, "새 홀", 3, 3);

        JsonNode preview = junghoon.send("GET", eventPath + "/venue-change/floor-plan", null, 200);
        assertThat(preview.get("zonesMatch").asBoolean()).isTrue();
        JsonNode groups = preview.get("reassignment").get("groups");
        assertThat(groups.size()).isEqualTo(2);
        assertThat(groups.get(0).get("invitation").asBoolean()).isFalse();
        assertThat(seatPairs(groups.get(0))).containsExactly("1열 1번 → 1열 1번", "1열 2번 → 1열 2번");
        assertThat(seatPairs(groups.get(1))).containsExactly("2열 3번 → 1열 3번");
        long lastSeat = preview.get("zones").get(0).get("seats").get(8).get("seatId").asLong();
        long invited = groups.get(1).get("seats").get(0).get("ticketId").asLong();

        Map<String, Object> change = venueChange();
        change.put("seats", List.of(Map.of("ticketId", invited, "seatId", 1)));
        assertThat(codeOf(junghoon.send("POST", eventPath + "/venue-change", change, 409))).isEqualTo("REASSIGNED_SEAT_NOT_USABLE");
        change.put("seats", List.of(Map.of("ticketId", invited, "seatId", lastSeat)));
        long request = junghoon.send("POST", eventPath + "/venue-change", change, 200).get("requestId").asLong();
        long later = buySeat(audience(), saturday, seats.get(3));

        Browser admin = admin();
        JsonNode review = admin.send("GET", reviewPath(request), null, 200);
        assertThat(review.get("newFloorPlan").asBoolean()).isTrue();
        assertThat(review.get("reassignment").get("groups").size()).as("신청한 뒤에 팔린 표까지").isEqualTo(3);
        admin.send("POST", reviewPath(request) + "/approval", null, 204);

        assertThat(seatsOf("BOOKING", booking)).containsExactly("새 홀 1-1", "새 홀 1-2");
        assertThat(seatsOf("BOOKING", later)).containsExactly("새 홀 1-3");
        assertThat(jdbcTemplate.queryForObject("SELECT seat.seat_row || '-' || seat.seat_number FROM ticket JOIN event_seat seat ON seat.id = seat_id "
                + "WHERE ticket.id = ?", String.class, invited)).isEqualTo("3-3");
        assertThat(count("SELECT count(*) FROM seat_reassignment WHERE event_id = ?")).isEqualTo(4);
        assertThat(count("SELECT count(*) FROM seat_stock WHERE event_id = ?")).as("새 좌석 9 × 두 회차").isEqualTo(18);
        assertThat(count("SELECT count(*) FROM seat_stock WHERE event_id = ? AND ticket_id IS NOT NULL")).isEqualTo(4);
        assertThat(count("SELECT count(*) FROM ticket WHERE event_id = ? AND exempt_venue_change")).as("모든 회차의 산 표").isEqualTo(4);
        assertThat(seatTexts(seoyeon)).isEqualTo(oldLabel);
        assertThat(seatTexts(minji)).contains("1열 1번");
        awaitNotices("VENUE_CHANGED", 3);
        assertThat(notices("VENUE_CHANGED")).anySatisfy(body -> assertThat(body).contains("R석 1열 1번 → R석 1열 1번", "R석 1열 2번 → R석 1열 2번"));
        assertThat(standingBooking).isPositive();
        assertThat(admin.send("GET", reviewPath(request), null, 200).get("reassignment").get("groups").size()).as("재배정표").isEqualTo(3);
        long emptySeat = jdbcTemplate.queryForObject("SELECT seat_id FROM seat_stock WHERE session_id = ? AND status = 'AVAILABLE' LIMIT 1",
                Long.class, saturday);
        assertThat(buySeat(audience(), saturday, emptySeat)).as("새 좌석을 판다").isPositive();
    }

    @Test
    @DisplayName("구역이 다르거나 자리가 모자라면 신청하지 못하고, 신청한 뒤 배치도를 고치면 승인하지 못한다")
    void refusals() throws Exception {
        openSales();
        buySeats(audience(), 2);
        assertThat(codeOf(junghoon.send("POST", eventPath + "/venue-change", venueChange(), 409))).isEqualTo("NEW_FLOOR_PLAN_REQUIRED");
        long draft = startDraft();
        long block = drawBlock(draft, "새 홀", 1, 1);

        JsonNode shortage = junghoon.send("GET", eventPath + "/venue-change/floor-plan", null, 200).get("reassignment").get("shortages").get(0);
        assertThat(shortage.get("tickets").asInt()).isEqualTo(2);
        assertThat(shortage.get("seats").asInt()).isEqualTo(1);
        assertThat(codeOf(junghoon.send("POST", eventPath + "/venue-change", venueChange(), 409))).isEqualTo("NEW_FLOOR_PLAN_SHORT_OF_SEATS");

        junghoon.send("DELETE", draftPath(draft) + "/blocks/" + block, null, 204);
        drawBlock(draft, "큰 홀", 2, 2);
        long request = junghoon.send("POST", eventPath + "/venue-change", venueChange(), 200).get("requestId").asLong();
        long zone = drawnZone(draft);
        junghoon.send("PUT", draftPath(draft) + "/zones/" + zone, Map.of("name", "S석", "color", "#FFAA00", "basePrice", 50_000), 200);
        assertThat(admin().send("GET", reviewPath(request), null, 200).get("reassignment").get("groups")).isEmpty();
        assertThat(codeOf(admin().send("POST", reviewPath(request) + "/approval", null, 409))).isEqualTo("NEW_FLOOR_PLAN_EDITED");
        admin().send("POST", reviewPath(request) + "/rejection", Map.of("reason", "배치도를 다시 확인해 주세요."), 204);

        assertThat(startDraft()).as("반려된 배치도를 이어서 고친다").isEqualTo(draft);
        assertThat(junghoon.send("GET", eventPath + "/venue-change/floor-plan", null, 200).get("zonesMatch").asBoolean()).isFalse();
        assertThat(codeOf(junghoon.send("POST", eventPath + "/venue-change", venueChange(), 409))).isEqualTo("NEW_FLOOR_PLAN_ZONES_DIFFER");
    }

    @Test
    @DisplayName("첫 회차가 시작한 뒤에는 배치를 바꿀 수 없다 — 기다리던 신청도 승인하지 못한다")
    void afterFirstSession() throws Exception {
        openSales();
        buyStanding(audience(), sunday, 1);
        long draft = startDraft();
        drawBlock(draft, "새 홀", 2, 2);
        long request = junghoon.send("POST", eventPath + "/venue-change", venueChange(), 200).get("requestId").asLong();
        moveTo(saturday, "2026-01-10");

        assertThat(codeOf(junghoon.send("POST", eventPath + "/venue-change/floor-plan", null, 409))).isEqualTo("FLOOR_PLAN_CHANGE_CLOSED");
        assertThat(codeOf(admin().send("POST", reviewPath(request) + "/approval", null, 409))).isEqualTo("FLOOR_PLAN_CHANGE_CLOSED");
    }

    private long buySeat(Browser audience, long sessionId, long seatId) throws Exception {
        long hold = start(audience, sessionId).get("holdId").asLong();
        audience.send("PUT", seatPath(hold, seatId), null, 200);
        return buy(audience, hold);
    }

    /** 이 행사에서 산 한 장을 취소한다. */
    private void cancelOne(Browser audience) throws Exception {
        String path = "/api/audience/events/" + publicAddress + "/cancellation";
        JsonNode choice = audience.send("GET", path, null, 200).get("bookings").get(0).get("choices").get(0);
        audience.send("POST", path, Map.of("choices", List.of(Map.of("ticketId", choice.get("ticketId").asLong(), "count", 1)),
                "expectedReturnAmount", choice.get("tickets").get(0).get("refundAmount").asLong()), 200);
    }

    /** 예매 내역에 보이는 좌석. */
    private static String seatTexts(Browser audience) throws Exception {
        return audience.send("GET", "/api/audience/bookings", null, 200).findValues("label").toString();
    }

    private long startDraft() throws Exception {
        return junghoon.send("POST", eventPath + "/venue-change/floor-plan", null, 200).get("draftEventId").asLong();
    }

    private String draftPath(long draft) {
        return eventPath.substring(0, eventPath.lastIndexOf('/') + 1) + draft;
    }

    private long drawnZone(long draft) {
        return jdbcTemplate.queryForObject("SELECT id FROM event_zone WHERE event_id = ? AND kind = 'DESIGNATED'", Long.class, draft);
    }

    /** 초안의 블록을 모두 지우고 새 블록 하나를 R석으로 얹는다. */
    private long drawBlock(long draft, String name, int rows, int columns) throws Exception {
        for (long old : jdbcTemplate.queryForList("SELECT id FROM event_block WHERE event_id = ? AND deleted_at IS NULL", Long.class, draft)) {
            junghoon.send("DELETE", draftPath(draft) + "/blocks/" + old, null, 204);
        }
        long block = junghoon.send("POST", draftPath(draft) + "/blocks", Map.of("name", name, "rows", rows, "columns", columns), 201)
                .get("blockId").asLong();
        junghoon.send("PUT", draftPath(draft) + "/seats/zone", Map.of("seatIds",
                jdbcTemplate.queryForList("SELECT id FROM event_seat WHERE block_id = ?", Long.class, block), "zoneId", drawnZone(draft)), 200);
        return block;
    }

    private static Map<String, Object> venueChange() {
        return new HashMap<>(Map.of("venueName", "소극장 물결", "venueAddress", "서울특별시 종로구 대학로 12", "newFloorPlan", true, "reason",
                "극장 설비 고장으로 옮깁니다."));
    }

    private static String reviewPath(long request) {
        return "/api/admin/event-change-requests/" + request;
    }

    private static List<String> seatPairs(JsonNode group) {
        return group.get("seats").valueStream().map(seat -> seat.get("oldSeat").asString() + " → " + seat.get("newSeat").asString()).toList();
    }

    private List<String> seatsOf(String parentKind, long parentId) {
        return jdbcTemplate.queryForList("""
                SELECT block.name || ' ' || seat.seat_row || '-' || seat.seat_number FROM ticket JOIN event_seat seat ON seat.id = seat_id
                JOIN event_block block ON block.id = seat.block_id WHERE parent_kind = ? AND parent_id = ? ORDER BY ticket.id""",
                String.class, parentKind, parentId);
    }
}
