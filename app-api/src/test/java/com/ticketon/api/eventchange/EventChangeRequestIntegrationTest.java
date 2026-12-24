package com.ticketon.api.eventchange;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;

/** 연기(#106)와 장소 변경(#107)의 신청부터 승인까지 돌린다. Docker가 없는 환경에서는 건너뛴다. */
@DisplayName("연기 · 장소 변경 신청과 승인 (진짜 PostgreSQL · 실제 서버)")
class EventChangeRequestIntegrationTest extends EventChangeTestSupport {

    private static final String REASON = "극장 설비 고장으로 옮깁니다.";

    @Container
    @ServiceConnection
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    @Test
    @DisplayName("연기를 승인하면 같은 좌석과 QR로 날짜만 바뀌고 이미 산 표에 면제가 붙는다. 뒤에 산 표는 다음 연기 때 면제된다")
    void postponedTwice() throws Exception {
        openSales();
        long before = buySeats(audience(), 2);
        long other = buyStanding(audience(), sunday, 1);
        List<Map<String, Object>> tickets = ticketsOf(before);
        handOverOwnership();
        assertThat(junghoon.send("GET", sessionPath(saturday, "postponement"), null, 200).get("bookingTickets").asInt()).isEqualTo(2);

        long request = postpone(saturday, "2027-05-15", 200).get("requestId").asLong();

        assertThat(dateOf(saturday)).as("승인 전").isEqualTo("2027-05-08");
        assertThat(codeOf(postpone(saturday, "2027-05-16", 409))).isEqualTo("CHANGE_REQUEST_ALREADY_PENDING");
        Browser admin = admin();
        JsonNode work = workOf(admin, request);
        assertThat(work.get("title").asString()).isEqualTo("새벽의 끝 · 연기");
        assertThat(work.get("dueDate").asString()).isEqualTo("2027-05-08");
        JsonNode review = admin.send("GET", reviewPath(request), null, 200);
        assertThat(review.get("bookingTickets").asInt()).isEqualTo(2);
        assertThat(review.get("sessions").get(0).get("after").get("date").asString()).isEqualTo("2027-05-15");

        admin.send("POST", reviewPath(request) + "/approval", null, 204);

        assertThat(dateOf(saturday)).isEqualTo("2027-05-15");
        assertThat(ticketsOf(before)).as("좌석과 QR은 그대로").isEqualTo(tickets);
        assertThat(exempted(before, "postponement")).isEqualTo(2);
        assertThat(exempted(other, "postponement")).isZero();
        awaitNotices("SESSION_POSTPONED", 1);
        assertThat(notices("SESSION_POSTPONED").getFirst()).contains("2027년 5월 8일(토) 19:00~21:00", "2027년 5월 15일(토) 19:00~21:00", REASON,
                "공제 없이 취소하실 수 있습니다");
        awaitOrganizerNotices("VENUE_SCHEDULE_CHANGE_APPROVED");
        assertThat(operationOf(request)).isEqualTo("변경 승인 — 새벽의 끝 · 연기 5월 8일(토) 19:00 → 5월 15일(토) 19:00");
        assertThat(workOf(admin, request)).isNull();
        assertThat(codeOf(admin.send("POST", reviewPath(request) + "/approval", null, 409))).isEqualTo("CHANGE_REQUEST_ALREADY_CLOSED");

        long after = buyStanding(audience(), saturday, 1);
        assertThat(exempted(after, "postponement")).isZero();
        long second = postpone(saturday, "2027-05-22", 200).get("requestId").asLong();
        admin.send("POST", reviewPath(second) + "/approval", null, 204);
        assertThat(exempted(after, "postponement")).isEqualTo(1);
        assertThat(exempted(before, "postponement")).isEqualTo(2);
    }

    @Test
    @DisplayName("반려하면 아무것도 바뀌지 않고 사유가 주최자에게 간다. 거둔 신청은 처리 목록에서 빠진다")
    void rejectedOrWithdrawn() throws Exception {
        openSales();
        long booking = buySeats(audience(), 1);
        long request = postpone(saturday, "2027-05-15", 200).get("requestId").asLong();
        Browser admin = admin();

        admin.send("POST", reviewPath(request) + "/rejection", Map.of("reason", "대관 확인서를 보내 주세요."), 204);

        assertThat(dateOf(saturday)).isEqualTo("2027-05-08");
        assertThat(exempted(booking, "postponement")).isZero();
        awaitOrganizerNotices("VENUE_SCHEDULE_CHANGE_REJECTED");
        assertThat(admin.send("GET", reviewPath(request), null, 200).get("rejectionReason").asString()).isEqualTo("대관 확인서를 보내 주세요.");

        long again = postpone(saturday, "2027-05-15", 200).get("requestId").asLong();
        JsonNode pending = junghoon.send("GET", eventPath + "/change-requests", null, 200).get("requests");
        assertThat(pending.size()).isEqualTo(1);
        assertThat(pending.get(0).get("requestId").asLong()).isEqualTo(again);
        junghoon.send("DELETE", eventPath + "/change-requests/" + again, null, 204);
        assertThat(workOf(admin, again)).isNull();
        assertThat(codeOf(admin.send("POST", reviewPath(again) + "/approval", null, 409))).isEqualTo("CHANGE_REQUEST_ALREADY_CLOSED");
    }

    @Test
    @DisplayName("장소와 일시를 함께 승인하면 한 사람에 한 번만 알리고 남은 회차의 표가 모두 면제된다")
    void venueAndTimeAtOnce() throws Exception {
        openSales();
        Browser seoyeon = audience();
        long seats = buySeats(seoyeon, 1);
        long standing = buyStanding(seoyeon, sunday, 1);
        JsonNode form = junghoon.send("GET", eventPath + "/venue-change", null, 200);
        assertThat(form.get("needsApproval").asBoolean()).isTrue();
        assertThat(form.get("bookingTickets").asInt()).isEqualTo(2);
        Map<String, Object> change = venueChange();
        change.put("sessions", List.of(Map.of("sessionId", saturday, "date", "2027-05-10", "startTime", "18:00", "endTime", "20:00")));

        long request = junghoon.send("POST", eventPath + "/venue-change", change, 200).get("requestId").asLong();
        assertThat(codeOf(postpone(saturday, "2027-05-20", 409))).isEqualTo("CHANGE_REQUEST_ALREADY_PENDING");
        admin().send("POST", reviewPath(request) + "/approval", null, 204);

        assertThat(jdbcTemplate.queryForMap("SELECT venue_name, venue_address FROM event WHERE id = ?", eventId))
                .containsEntry("venue_name", "소극장 물결").containsEntry("venue_address", "서울특별시 종로구 대학로 12");
        assertThat(dateOf(saturday)).isEqualTo("2027-05-10");
        assertThat(exempted(seats, "venue_change")).isEqualTo(1);
        assertThat(exempted(standing, "venue_change")).isEqualTo(1);
        awaitNotices("VENUE_CHANGED", 1);
        assertThat(notices("VENUE_CHANGED").getFirst()).contains("새벽 소극장", "소극장 물결", "일시도 함께 바뀌었습니다", "2027년 5월 10일(월) 18:00~20:00");
        assertThat(notices("SESSION_POSTPONED")).isEmpty();
    }

    @Test
    @DisplayName("예매가 열리기 전에는 바로 고치지만, 초대권을 받은 사람이 있으면 승인을 받아야 한다")
    void beforeOpening() throws Exception {
        junghoon.send("PUT", eventPath + "/staff-seats/exclusion", Map.of("seatIds", seats.subList(0, 1), "excluded", true), 200);
        jdbcTemplate.update("UPDATE event SET booking_opens_at = now() + interval '3 days' WHERE id = ?", eventId);
        assertThat(junghoon.send("POST", eventPath + "/sales-start", null, 200).get("status").asString()).isEqualTo("AWAITING_OPEN");
        assertThat(codeOf(junghoon.send("POST", eventPath + "/venue-change", venueChange(), 409))).isEqualTo("VENUE_CHANGE_NEEDS_NO_APPROVAL");
        invite(seats.getFirst());

        assertThat(codeOf(junghoon.send("PUT", eventPath + "/basic-information", Map.of("title", TITLE, "type", "PERFORMANCE", "categoryName",
                "연극", "introduction", "극단 새벽의 신작입니다.", "venueName", "소극장 물결", "venueAddress", "서울특별시 종로구 대학로 12"), 409)))
                .isEqualTo("VENUE_CHANGE_NEEDS_ADMIN_APPROVAL");
        long request = junghoon.send("POST", eventPath + "/venue-change", venueChange(), 200).get("requestId").asLong();
        Browser admin = admin();
        assertThat(admin.send("GET", reviewPath(request), null, 200).get("invitationTickets").asInt()).isEqualTo(1);
        admin.send("POST", reviewPath(request) + "/approval", null, 204);

        assertThat(jdbcTemplate.queryForObject("SELECT venue_name FROM event WHERE id = ?", String.class, eventId)).isEqualTo("소극장 물결");
        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> assertThat(jdbcTemplate.queryForObject("""
                SELECT count(*) FROM invitation_direct_notice JOIN invitation ON invitation.id = invitation_id
                WHERE event_id = ?""", Long.class, eventId)).as("직접 알려야 할 초대권").isEqualTo(1));
    }

    @Test
    @DisplayName("기다리는 사이 그 회차를 취소하면 신청도 거둔다")
    void sessionCancelledMeanwhile() throws Exception {
        openSales();
        long request = postpone(saturday, "2027-05-15", 200).get("requestId").asLong();
        gatewayRefunds();

        junghoon.send("POST", sessionPath(saturday, "cancellation"), organizerCause(), 200);

        assertThat(admin().send("GET", reviewPath(request), null, 200).get("status").asString()).isEqualTo("WITHDRAWN");
    }

    private JsonNode postpone(long sessionId, String date, int expectedStatus) throws Exception {
        return junghoon.send("POST", sessionPath(sessionId, "postponement"), Map.of("date", date, "startTime", "19:00", "endTime", "21:00",
                "reason", REASON), expectedStatus);
    }

    private static Map<String, Object> venueChange() {
        return new HashMap<>(Map.of("venueName", "소극장 물결", "venueAddress", "서울특별시 종로구 대학로 12", "reason", REASON));
    }

    /** 링크만 만든 초대권 — 운영진이 직접 전한다. */
    private void invite(long seatId) throws Exception {
        junghoon.send("POST", eventPath + "/invitations", Map.of("kind", "GROUP", "sessionIds", List.of(saturday), "guests",
                List.of(Map.of("recipient", "평론가", "seatIds", List.of(seatId))), "delivery", "COPY_LINK", "confirmed", true), 201);
    }

    private static String reviewPath(long request) {
        return "/api/admin/event-change-requests/" + request;
    }

    private static JsonNode workOf(Browser admin, long request) throws Exception {
        return admin.send("GET", "/api/admin/work-queue", null, 200).get("items").valueStream()
                .filter(item -> item.get("kind").asString().equals("EVENT_CHANGE_REQUEST") && item.get("targetId").asLong() == request)
                .findFirst().orElse(null);
    }

    private String dateOf(long sessionId) {
        return jdbcTemplate.queryForObject("SELECT calendar_date::text FROM event_date WHERE id = (SELECT date_id FROM event_session WHERE id = ?)",
                String.class, sessionId);
    }

    private List<Map<String, Object>> ticketsOf(long bookingId) {
        return jdbcTemplate.queryForList("""
                SELECT ticket.id, seat_id, qr_key, session_id FROM ticket JOIN ticket_session ON ticket_id = ticket.id
                WHERE parent_kind = 'BOOKING' AND parent_id = ? ORDER BY ticket.id""", bookingId);
    }

    private long exempted(long bookingId, String cause) {
        Long exempted = jdbcTemplate.queryForObject("SELECT count(*) FROM ticket WHERE parent_kind = 'BOOKING' AND parent_id = ? AND exempt_"
                + cause, Long.class, bookingId);
        assertThat(exempted).isNotNull();
        return exempted;
    }

    private void awaitOrganizerNotices(String kind) {
        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM notification_send_record WHERE kind = ?", Long.class, kind)).isPositive());
    }

    private String operationOf(long request) {
        return jdbcTemplate.queryForObject("SELECT summary FROM admin_operation_record WHERE target_kind = 'EVENT_CHANGE_REQUEST' AND target_id = ?",
                String.class, request);
    }
}
