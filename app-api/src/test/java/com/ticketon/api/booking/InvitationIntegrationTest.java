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

/** 초대권 발권 · 회수 · 다시 보내기(#86)를 서버 전체와 진짜 PostgreSQL로 본다 — 박정훈이 기자석과 협찬사 자리를 챙긴다. */
@DisplayName("초대권 — 발권 · 회수 · 다시 보내기 (진짜 PostgreSQL)")
class InvitationIntegrationTest extends SeatHoldTestSupport {

    @Container
    @ServiceConnection
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    /** 발송 기록은 연락처로 찾으므로 테스트마다 다른 주소를 쓴다. */
    private static final String PRESS = "press-invitation@example.com";

    private void makeStaffSeats(List<Long> seatIds) throws Exception {
        junghoon.send("PUT", eventPath + "/staff-seats/exclusion", Map.of("seatIds", seatIds, "excluded", true), 200);
    }

    private void reserveStanding(int count) throws Exception {
        junghoon.send("PUT", eventPath + "/staff-seats/reservation", Map.of("zoneId", standing, "count", count), 200);
    }

    private JsonNode issue(Map<String, Object> changes, int expectedStatus) throws Exception {
        Map<String, Object> request = new HashMap<>(Map.of("kind", "GROUP", "sessionIds", List.of(saturday), "delivery", "COPY_LINK"));
        request.putAll(changes);
        return junghoon.send("POST", eventPath + "/invitations", request, expectedStatus);
    }

    private JsonNode issueSeats(List<Long> seatIds, int expectedStatus) throws Exception {
        return issue(Map.of("guests", List.of(Map.of("recipient", "○○기업", "seatIds", seatIds))), expectedStatus);
    }

    private static long idOf(JsonNode issued) {
        return issued.get("invitations").get(0).get("invitationId").asLong();
    }

    private static String codeOf(JsonNode error) {
        return error.get("code").asString();
    }

    private String seatStatus(long seatId) {
        return jdbcTemplate.queryForObject("SELECT status FROM seat_stock WHERE seat_id = ? AND session_id = ?", String.class, seatId, saturday);
    }

    private List<Long> ticketsOf(long invitationId) {
        return jdbcTemplate.queryForList("SELECT id FROM ticket WHERE parent_kind = 'INVITATION' AND parent_id = ? ORDER BY sequence",
                Long.class, invitationId);
    }

    private List<String> operations() {
        return jdbcTemplate.queryForList("SELECT summary FROM staff_operation_record WHERE target_id = ? AND summary LIKE '초대권%' ORDER BY id",
                String.class, eventId);
    }

    /** 토요일 회차를 오늘로 옮긴다 — 예매는 시작 1시간 전에 마감됐고 공연은 아직 끝나지 않았다. */
    private void playSaturdayNow() {
        jdbcTemplate.update("""
                UPDATE event_date SET calendar_date = (now() AT TIME ZONE 'Asia/Seoul')::date
                WHERE id = (SELECT date_id FROM event_session WHERE id = ?)""", saturday);
        jdbcTemplate.update("UPDATE event_session SET start_time = '00:00', end_time = NULL WHERE id = ?", saturday);
    }

    @Test
    @DisplayName("단체 — 관계자석에 티켓이 좌석마다 생기고 링크가 나온다. 조작 기록이 남고, 관객의 매수 제한에는 들지 않는다")
    void group() throws Exception {
        makeStaffSeats(seats.subList(0, 3));
        openSales();

        JsonNode issued = issueSeats(seats.subList(0, 3), 201).get("invitations").get(0);

        assertThat(issued.get("ticketCount").asInt()).isEqualTo(3);
        assertThat(issued.get("link").asString()).matches("https?://[^/]+/i/[A-Za-z0-9_-]{32}");
        assertThat(ticketsOf(issued.get("invitationId").asLong())).hasSize(3);
        assertThat(seats.subList(0, 3)).allSatisfy(seat -> assertThat(seatStatus(seat)).isEqualTo("INVITED"));
        assertThat(operations()).containsExactly("초대권 3장 발권 · ○○기업");
    }

    @Test
    @DisplayName("판매 대기에는 확인을 받아야 발권하고, 발권한 좌석의 판매 제외는 못 풀고 그 회차는 못 지운다. 작성 중에는 발권하지 못한다")
    void confirmationWhileAwaitingOpen() throws Exception {
        makeStaffSeats(seats.subList(0, 1));
        assertThat(codeOf(issueSeats(seats.subList(0, 1), 409))).isEqualTo("DRAFT_EVENT_NOT_INVITABLE");
        jdbcTemplate.update("UPDATE event SET status = 'AWAITING_OPEN', booking_opens_at = now() + interval '7 days' WHERE id = ?", eventId);

        assertThat(codeOf(issueSeats(seats.subList(0, 1), 409))).isEqualTo("INVITATION_CONFIRMATION_REQUIRED");
        issue(Map.of("confirmed", true, "guests", List.of(Map.of("recipient", "기자석", "seatIds", seats.subList(0, 1)))), 201);

        assertThat(codeOf(junghoon.send("PUT", eventPath + "/staff-seats/exclusion",
                Map.of("seatIds", seats.subList(0, 1), "excluded", false), 409))).isEqualTo("INVITED_SEAT_EXCLUSION_LOCKED");
        junghoon.send("DELETE", eventPath + "/schedule/sessions/" + saturday, null, 409);
        junghoon.send("DELETE", eventPath + "/schedule/sessions/" + sunday, null, 204);
    }

    @Test
    @DisplayName("한 자리라도 관계자석이 아니면 아무것도 발권하지 않는다")
    void allOrNothing() throws Exception {
        makeStaffSeats(seats.subList(0, 1));
        openSales();

        assertThat(codeOf(issueSeats(seats.subList(0, 2), 409))).isEqualTo("INVITATION_NEEDS_EXCLUDED_SEAT");

        assertThat(count("SELECT count(*) FROM invitation WHERE event_id = ?")).isZero();
        assertThat(seatStatus(seats.get(0))).isEqualTo("EXCLUDED");
    }

    @Test
    @DisplayName("당일 평론가 — 그 회차의 예매가 마감되면 안 팔린 일반 좌석에도 초대하고, 회수하면 빈자리로 돌아간다")
    void criticOnTheDay() throws Exception {
        openSales();
        playSaturdayNow();

        long invitation = idOf(issueSeats(seats.subList(0, 1), 201));
        assertThat(seatStatus(seats.get(0))).isEqualTo("INVITED");

        junghoon.send("POST", eventPath + "/invitations/" + invitation + "/recall", Map.of(), 204);
        assertThat(seatStatus(seats.get(0))).isEqualTo("AVAILABLE");
    }

    @Test
    @DisplayName("일부 회수 — 고른 티켓만 무효가 되고 좌석은 관계자석으로 돌아간다. 다시 회수하면 막히고, 남은 전부를 회수할 수 있다")
    void recallSome() throws Exception {
        makeStaffSeats(seats.subList(0, 3));
        openSales();
        long invitation = idOf(issueSeats(seats.subList(0, 3), 201));
        List<Long> tickets = ticketsOf(invitation);
        String recall = eventPath + "/invitations/" + invitation + "/recall";

        junghoon.send("POST", recall, Map.of("ticketIds", tickets.subList(0, 1)), 204);
        assertThat(seats.subList(0, 3).stream().map(this::seatStatus)).containsExactly("EXCLUDED", "INVITED", "INVITED");
        assertThat(codeOf(junghoon.send("POST", recall, Map.of("ticketIds", tickets.subList(0, 1)), 409))).isEqualTo("TICKET_ALREADY_CANCELLED");
        junghoon.send("POST", recall, Map.of("ticketIds", List.of(999_999)), 404);

        junghoon.send("POST", recall, Map.of(), 204);
        assertThat(jdbcTemplate.queryForList("SELECT DISTINCT cancellation_reason FROM ticket WHERE parent_kind = 'INVITATION' AND parent_id = ?",
                String.class, invitation)).containsExactly("INVITATION_RECALLED");
        assertThat(codeOf(junghoon.send("POST", recall, Map.of(), 409))).isEqualTo("INVITATION_ALREADY_RECALLED");
        assertThat(operations()).containsExactly("초대권 3장 발권 · ○○기업", "초대권 1장 회수 · ○○기업", "초대권 2장 회수 · ○○기업");
    }

    @Test
    @DisplayName("묶음권 초대 — 두 명을 이틀 초대하면 티켓 두 장이고 날마다 두 자리를 쓴다. 확보한 수를 넘지 못한다")
    void severalDays() throws Exception {
        reserveStanding(2);
        openSales();
        Map<String, Object> bothDays = Map.of("sessionIds", List.of(sunday, saturday), "quantityZoneId", standing);

        Map<String, Object> three = new HashMap<>(bothDays);
        three.put("guests", List.of(Map.of("recipient", "협찬사", "headcount", 3)));
        issue(three, 409);
        Map<String, Object> two = new HashMap<>(bothDays);
        two.put("guests", List.of(Map.of("recipient", "협찬사", "headcount", 2)));
        long invitation = idOf(issue(two, 201));

        assertThat(ticketsOf(invitation)).hasSize(2);
        assertThat(jdbcTemplate.queryForList("SELECT invited_count FROM quantity_zone_stock WHERE event_id = ? ORDER BY session_id",
                Integer.class, eventId)).containsExactly(2, 2);
        junghoon.send("POST", eventPath + "/invitations/" + invitation + "/recall", Map.of("ticketIds", ticketsOf(invitation).subList(0, 1)), 204);
        assertThat(jdbcTemplate.queryForList("SELECT invited_count FROM quantity_zone_stock WHERE event_id = ? ORDER BY session_id",
                Integer.class, eventId)).containsExactly(1, 1);
    }

    @Test
    @DisplayName("개별 — 받는 사람마다 초대권과 링크가 하나씩이고, 문자로 보내면 저마다 문자가 나간다. 연락처가 없으면 막힌다")
    void individual() throws Exception {
        makeStaffSeats(seats.subList(0, 2));
        openSales();
        Map<String, Object> critic = Map.of("recipient", "김평론", "phoneNumber", "010-1111-2222", "seatIds", List.of(seats.get(0)));

        assertThat(codeOf(issue(Map.of("kind", "INDIVIDUAL", "delivery", "SMS", "guests", List.of(critic,
                Map.of("recipient", "이기자", "seatIds", List.of(seats.get(1))))), 409))).isEqualTo("CONTACT_REQUIRED_FOR_DELIVERY");
        JsonNode issued = issue(Map.of("kind", "INDIVIDUAL", "delivery", "SMS", "guests", List.of(critic,
                Map.of("recipient", "이기자", "phoneNumber", "01033334444", "seatIds", List.of(seats.get(1))))), 201).get("invitations");

        assertThat(issued.valueStream().map(one -> one.get("recipient").asString())).containsExactly("김평론", "이기자");
        assertThat(issued.valueStream().map(one -> one.get("link").asString()).distinct()).hasSize(2);
        assertThat(count("SELECT count(*) FROM invitation WHERE event_id = ? AND delivery = 'SMS'")).isEqualTo(2);
        assertThat(sentTo("01033334444")).isEqualTo(1);
        assertThat(operations()).containsExactly("초대권 2장 발권 · 김평론 외 1명");
    }

    @Test
    @DisplayName("다시 보내기 — 새로 적은 이메일이 남고 같은 링크가 나간다. 다른 행사의 초대권이면 404다")
    void resend() throws Exception {
        makeStaffSeats(seats.subList(0, 1));
        openSales();
        JsonNode issued = issueSeats(seats.subList(0, 1), 201);
        String resend = eventPath + "/invitations/" + idOf(issued) + "/resend";

        assertThat(codeOf(junghoon.send("POST", resend, Map.of("delivery", "EMAIL"), 409))).isEqualTo("CONTACT_REQUIRED_FOR_DELIVERY");
        junghoon.send("POST", resend, Map.of("delivery", "EMAIL", "email", PRESS), 204);
        junghoon.send("POST", resend, Map.of("delivery", "EMAIL"), 204);

        assertThat(sentTo(PRESS)).isEqualTo(2);
        junghoon.send("POST", resend, Map.of("delivery", "COPY_LINK"), 400);
        junghoon.send("POST", eventPath + "/invitations/999999/resend", Map.of("delivery", "EMAIL"), 404);
    }

    @Test
    @DisplayName("맞지 않는 요청은 400이다 — 개별인데 두 장, 단체인데 두 사람, 같은 좌석 두 번, 받는 사람 빈칸, 좌석도 사람 수도 없음")
    void invalidRequests() throws Exception {
        openSales();
        Map<String, Object> two = Map.of("recipient", "김기자", "seatIds", seats.subList(0, 2));

        issue(Map.of("kind", "INDIVIDUAL", "guests", List.of(two)), 400);
        issue(Map.of("guests", List.of(two, Map.of("recipient", "이기자", "seatIds", seats.subList(2, 3)))), 400);
        issueSeats(List.of(seats.get(0), seats.get(0)), 400);
        issue(Map.of("guests", List.of(Map.of("recipient", " ", "seatIds", seats.subList(0, 1)))), 400);
        issue(Map.of("guests", List.of(Map.of("recipient", "김기자"))), 400);
        issue(Map.of("quantityZoneId", standing, "guests", List.of(Map.of("recipient", "김기자", "headcount", 201))), 400);
    }

    @Test
    @DisplayName("연석 추천과 쓸 수 있는 자리 — 마감 전에는 관계자석에서만, 이미 초대한 자리는 빼고 찾는다")
    void recommendation() throws Exception {
        // 1층 2열 4번 — 1열 1~3번과 2열 1~2번이 관계자석이다
        List<Long> staffSeats = List.of(seats.get(0), seats.get(1), seats.get(2), seats.get(4), seats.get(5));
        makeStaffSeats(staffSeats);
        reserveStanding(2);
        openSales();
        String recommend = eventPath + "/invitations/recommended-seats?sessionId=" + saturday + "&count=";

        JsonNode oneRow = junghoon.send("GET", recommend + 3, null, 200);
        assertThat(ids(oneRow.get("seatIds"))).isEqualTo(seats.subList(0, 3));
        assertThat(oneRow.get("rowCount").asInt()).isEqualTo(1);
        assertThat(ids(junghoon.send("GET", recommend + 5, null, 200).get("seatIds"))).isEqualTo(staffSeats);
        assertThat(ids(junghoon.send("GET", recommend + 6, null, 200).get("seatIds"))).isEmpty();
        assertThat(ids(junghoon.send("GET", recommend + "1&zoneId=" + standing, null, 200).get("seatIds"))).isEmpty();

        issueSeats(seats.subList(0, 1), 201);
        JsonNode places = junghoon.send("GET", eventPath + "/invitations/places?sessionIds=" + saturday, null, 200);
        assertThat(ids(places.get("seatIds"))).isEqualTo(staffSeats.subList(1, 5));
        assertThat(places.get("quantityZones").get(0).get("headcount").asInt()).isEqualTo(2);
        assertThat(ids(junghoon.send("GET", eventPath + "/invitations/places?sessionIds=" + saturday + "," + sunday, null, 200)
                .get("seatIds"))).isEmpty();
        junghoon.send("GET", eventPath + "/invitations/places?sessionIds=", null, 400);
    }

    private static List<Long> ids(JsonNode array) {
        return array.valueStream().map(JsonNode::asLong).toList();
    }

    private int sentTo(String address) {
        return jdbcTemplate.queryForObject(
                "SELECT count(*) FROM notification_send_record WHERE kind = 'INVITATION_DELIVERED' AND recipient_address = ? AND succeeded",
                Integer.class, address);
    }
}
