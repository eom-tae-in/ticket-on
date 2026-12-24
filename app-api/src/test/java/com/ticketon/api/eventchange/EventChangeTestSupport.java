package com.ticketon.api.eventchange;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;

import com.ticketon.api.booking.BoughtTicketsTestSupport;
import com.ticketon.domain.payment.GatewayPayment;
import com.ticketon.domain.payment.GatewayPaymentStatus;
import com.ticketon.domain.payment.PaymentCancelRequest;
import com.ticketon.domain.payment.PaymentGatewayResult;
import com.ticketon.domain.pricing.Money;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.JsonNode;

/** 행사에 사고가 났을 때를 돌리는 시험의 공통 준비 — 토요일 · 일요일 회차에 표가 팔렸고, 결제 업체만 가짜다. */
abstract class EventChangeTestSupport extends BoughtTicketsTestSupport {

    protected static final String TITLE = "새벽의 끝";

    /** 토요일 R석을 앞에서부터 산다. */
    protected long buySeats(Browser audience, int count) throws Exception {
        return buy(audience, holdSeats(audience, count));
    }

    protected long buyStanding(Browser audience, long sessionId, int count) throws Exception {
        long hold = start(audience, sessionId).get("holdId").asLong();
        chooseStanding(audience, hold, count, 200);
        return buy(audience, hold);
    }

    /** 이틀을 묶은 스탠딩 2일권(10% 할인)을 판다. 판매를 시작하기 전에 부른다. */
    protected long sellBundle() throws Exception {
        List<Long> dates = jdbcTemplate.queryForList("SELECT id FROM event_date WHERE event_id = ? ORDER BY calendar_date", Long.class, eventId);
        junghoon.send("POST", eventPath + "/bundle-products", Map.of("name", "2일권", "dateIds", dates, "zoneIds", List.of(standing),
                "discountRate", 10), 201);
        return count("SELECT id FROM bundle_product WHERE event_id = ?");
    }

    protected long buyBundle(Browser audience, long bundle, int count) throws Exception {
        long hold = audience.send("POST", holdsPath(), Map.of("sessionIds", List.of(saturday, sunday), "bundleProductId", bundle), 200)
                .get("holdId").asLong();
        chooseStanding(audience, hold, count, 200);
        return buy(audience, hold);
    }

    protected void gatewayRefunds() {
        given(paymentGatewayPort.cancel(any())).willAnswer(call -> {
            PaymentCancelRequest request = call.getArgument(0);
            return new PaymentGatewayResult.Success(new GatewayPayment(request.paymentKey(), "주문", GatewayPaymentStatus.PARTIALLY_CANCELLED,
                    request.amount(), Money.ZERO));
        });
    }

    protected static Map<String, Object> organizerCause() {
        return new HashMap<>(Map.of("cause", "ORGANIZER_CIRCUMSTANCES", "eventTitle", TITLE));
    }

    protected static Map<String, Object> forceMajeure() {
        return new HashMap<>(Map.of("cause", "FORCE_MAJEURE", "explanation", "태풍 경보로 서울시가 야외 행사 중지를 요청했습니다.", "eventTitle", TITLE));
    }

    protected String sessionPath(long sessionId, String action) {
        return eventPath + "/sessions/" + sessionId + "/" + action;
    }

    /** 회차를 다른 날로 옮긴다 — 시각은 그대로 19:00~21:00이다. */
    protected void moveTo(long sessionId, String date) {
        jdbcTemplate.update("UPDATE event_date SET calendar_date = ?::date WHERE id = (SELECT date_id FROM event_session WHERE id = ?)", date,
                sessionId);
    }

    /** 예매 건의 티켓 가운데 앞에서부터 몇 장이 그 회차에 입장했다. */
    protected void enter(long bookingId, long sessionId, int count) {
        jdbcTemplate.update("INSERT INTO event_entrance (event_id, name) VALUES (?, '정문') ON CONFLICT DO NOTHING", eventId);
        jdbcTemplate.update("""
                INSERT INTO entry_record (event_id, ticket_id, session_id, entrance_id, entered_at, method, forced)
                SELECT ticket.event_id, ticket.id, ?, event_entrance.id, now(), 'QR', false
                FROM ticket JOIN event_entrance ON event_entrance.event_id = ticket.event_id
                WHERE parent_kind = 'BOOKING' AND parent_id = ? ORDER BY ticket.id LIMIT ?""", sessionId, bookingId, count);
    }

    protected static String codeOf(JsonNode error) {
        return error.get("code").asString();
    }

    protected JsonNode history(Browser audience, long bookingId) throws Exception {
        return audience.send("GET", "/api/audience/bookings/" + bookingId + "/payment-history", null, 200);
    }

    protected static List<String> linesOf(JsonNode history) {
        return history.get("entries").valueStream().map(entry -> entry.get("kind").asString() + " " + entry.get("amount").asLong()).toList();
    }

    protected String eventStatus() {
        return jdbcTemplate.queryForObject("SELECT status FROM event WHERE id = ?", String.class, eventId);
    }

    protected List<String> operations() {
        return jdbcTemplate.queryForList("SELECT summary FROM staff_operation_record WHERE target_id = ? ORDER BY id DESC", String.class, eventId);
    }

    /** 이 행사의 관객이 알림함에서 받은 알림의 수. 알림은 저장한 뒤 이어서 나가므로 기다린다. */
    protected void awaitNotices(String kind, int expected) {
        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> assertThat(notices(kind)).hasSize(expected));
    }

    protected List<String> notices(String kind) {
        return jdbcTemplate.queryForList("""
                SELECT body FROM audience_notification_inbox WHERE kind = ? AND audience_account_id IN
                    (SELECT audience_account_id FROM booking WHERE event_id = ?)""", String.class, kind, eventId);
    }
}
