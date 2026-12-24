package com.ticketon.api.booking;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;

/** 실제 HTTP 요청으로 결제 화면과 결제 요청을 돌린다(#73 완료 조건). Docker가 없는 환경에서는 건너뛴다. */
@DisplayName("결제 화면과 결제 요청 (진짜 PostgreSQL · 실제 서버)")
class BookingRequestIntegrationTest extends SeatHoldTestSupport {

    @Container
    @ServiceConnection
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    @Test
    @DisplayName("결제 화면에는 자리 표기와 가격, 가린 전화번호, 받아야 하는 확인이 보인다")
    void form() throws Exception {
        openSales();
        Browser seoyeon = audience();
        long hold = holdSeats(seoyeon, 2);

        JsonNode form = seoyeon.send("GET", formPath(hold), null, 200);

        assertThat(form.get("tickets")).extracting(ticket -> ticket.get("place").asString()).containsExactly("R석 1열 1번", "R석 1열 2번");
        assertThat(form.get("totalPrice").asLong()).isEqualTo(100_000);
        assertThat(form.get("couponApplied").asBoolean()).isFalse();
        assertThat(form.get("bookerName").asString()).isEqualTo("김서연");
        assertThat(form.get("bookerPhoneNumber").asString()).matches("010-\\*{4}-\\d{4}");
        assertThat(form.get("consents")).extracting(consent -> consent.get("item").asString()).containsExactly("CANCELLATION_POLICY");
        assertThat(audience().send("GET", formPath(hold), null, 404).get("code").asString()).isEqualTo("SEAT_HOLD_NOT_FOUND");
    }

    @Test
    @DisplayName("결제를 요청하면 숫자 12자리 예매번호와 금액이 나오고 7분이 남는다. 산 것과 확인이 그대로 남는다")
    void request() throws Exception {
        openSales();
        Browser seoyeon = audience();
        long hold = holdSeats(seoyeon, 2);

        JsonNode payment = requestPayment(seoyeon, hold, null, 201);

        assertThat(payment.get("bookingNumber").asString()).matches("\\d{12}");
        assertThat(payment.get("amount").asLong()).isEqualTo(100_000);
        assertThat(payment.get("orderName").asString()).isEqualTo("새벽의 끝 2매");
        assertThat(payment.get("secondsLeft").asLong()).isBetween(410L, 420L);
        assertThat(seoyeon.send("GET", "/api/audience/seat-holds/" + hold, null, 200).get("inPayment").asBoolean()).isTrue();
        assertThat(count("SELECT count(*) FROM booking WHERE event_id = ? AND status = 'AWAITING_PAYMENT' AND age_group = 'TWENTIES'")).isEqualTo(1);
        assertThat(count("SELECT count(*) FROM booking_ticket_session WHERE event_id = ? AND price = 50000")).isEqualTo(2);
        assertThat(count("SELECT count(*) FROM booking_consent c JOIN booking b ON b.id = c.booking_id WHERE b.event_id = ?")).isEqualTo(1);
    }

    @Test
    @DisplayName("다시 결제하면 앞의 예매 건은 끝나고 새 예매번호가 나오며, 쿠폰은 한 번만 쓰이고 7분은 새로 돌지 않는다")
    void requestAgain() throws Exception {
        issueCoupon("SPRING20", 20, 10);
        openSales();
        Browser seoyeon = audience();
        long hold = holdSeats(seoyeon, 1);
        JsonNode first = requestPayment(seoyeon, hold, "spring20", 201);
        jdbcTemplate.update("UPDATE seat_hold SET expires_at = now() + interval '3 minutes' WHERE id = ?", hold);

        JsonNode second = requestPayment(seoyeon, hold, "SPRING20", 201);

        assertThat(second.get("amount").asLong()).isEqualTo(40_000);
        assertThat(second.get("bookingNumber")).isNotEqualTo(first.get("bookingNumber"));
        assertThat(second.get("secondsLeft").asLong()).isLessThanOrEqualTo(180);
        assertThat(count("SELECT count(*) FROM booking WHERE event_id = ? AND failure_code = 'PAYMENT_RESTARTED'")).isEqualTo(1);
        assertThat(count("SELECT used_count FROM coupon WHERE event_id = ?")).isEqualTo(1);

        requestPayment(seoyeon, hold, null, 201);
        assertThat(count("SELECT used_count FROM coupon WHERE event_id = ?")).isZero();
    }

    @Test
    @DisplayName("앞의 결제 결과를 확인하고 있으면 다시 결제할 수 없다")
    void beingConfirmed() throws Exception {
        openSales();
        Browser seoyeon = audience();
        long hold = holdSeats(seoyeon, 1);
        requestPayment(seoyeon, hold, null, 201);
        jdbcTemplate.update("UPDATE booking SET status = 'NEEDS_CONFIRMATION' WHERE seat_hold_id = ?", hold);

        assertThat(requestPayment(seoyeon, hold, null, 409).get("code").asString()).isEqualTo("PAYMENT_BEING_CONFIRMED");
    }

    @Test
    @DisplayName("조기예매와 쿠폰은 티켓마다 유리한 하나만 — 30% 조기예매 자리는 그대로, 정가 자리에만 20% 쿠폰이 들어간다")
    void betterDiscountPerTicket() throws Exception {
        addEarlyBirdOfOne();
        issueCoupon("SPRING20", 20, 10);
        openSales();
        Browser seoyeon = audience();
        long hold = holdSeats(seoyeon, 2);
        assertThat(seoyeon.send("GET", formPath(hold), null, 409).get("code").asString()).isEqualTo("REGULAR_PRICE_NOT_CONFIRMED");
        seoyeon.send("POST", "/api/audience/seat-holds/" + hold + "/regular-price/confirm", null, 200);

        JsonNode form = seoyeon.send("GET", formPath(hold) + "?couponCode=SPRING20", null, 200);

        assertThat(form.get("tickets")).extracting(ticket -> ticket.get("discountKind").asString()).containsExactly("EARLY_BIRD", "COUPON");
        assertThat(form.get("couponDiscount").asLong()).isEqualTo(10_000);
        assertThat(form.get("totalPrice").asLong()).isEqualTo(75_000);
        assertThat(count("SELECT used_count FROM coupon WHERE event_id = ?")).isZero();
        assertThat(requestPayment(seoyeon, hold, "SPRING20", 201).get("amount").asLong()).isEqualTo(75_000);
    }

    @Test
    @DisplayName("없는 코드는 쓸 수 없고, 선착순 한 번짜리 쿠폰은 한 관객만 쓴다 — 못 쓴 관객의 예매 건은 남지 않는다")
    void unusableCoupon() throws Exception {
        issueCoupon("ONLYONE", 10, 1);
        openSales();
        Browser seoyeon = audience();
        Browser friend = audience();
        long hold = holdSeats(seoyeon, 1);
        long friendHold = start(friend, sunday).get("holdId").asLong();
        friend.send("PUT", seatPath(friendHold, seats.getFirst()), null, 200);

        assertThat(seoyeon.send("GET", formPath(hold) + "?couponCode=NOPE", null, 409).get("code").asString())
                .isEqualTo("COUPON_NOT_USABLE_FOR_EVENT");
        List<Integer> answers = atOnce(() -> seoyeon.exchange("POST", bookingsPath(hold), paymentRequest("ONLYONE", "CANCELLATION_POLICY")),
                () -> friend.exchange("POST", bookingsPath(friendHold), paymentRequest("ONLYONE", "CANCELLATION_POLICY")))
                .stream().map(response -> response.statusCode()).toList();

        assertThat(answers).containsExactlyInAnyOrder(201, 409);
        assertThat(count("SELECT count(*) FROM booking WHERE event_id = ?")).isEqualTo(1);
        assertThat(count("SELECT used_count FROM coupon WHERE event_id = ?")).isEqualTo(1);
    }

    @Test
    @DisplayName("시야제한석은 확인이 빠지면 거절하고, 모두 체크하면 받는다")
    void restrictedViewConsent() throws Exception {
        jdbcTemplate.update("UPDATE event_seat SET attribute = 'RESTRICTED_VIEW' WHERE id = ?", seats.getFirst());
        openSales();
        Browser seoyeon = audience();
        long hold = holdSeats(seoyeon, 1);

        assertThat(requestPayment(seoyeon, hold, null, 409).get("code").asString()).isEqualTo("BOOKING_CONSENT_MISSING");
        assertThat(count("SELECT count(*) FROM booking WHERE event_id = ?")).isZero();

        seoyeon.send("POST", bookingsPath(hold), paymentRequest(null, "CANCELLATION_POLICY", "RESTRICTED_VIEW_SEAT"), 201);
    }

    @Test
    @DisplayName("판매를 멈췄거나, 고른 것이 없거나, 시간이 끝났으면 결제로 가지 못한다")
    void cannotPay() throws Exception {
        openSales();
        Browser seoyeon = audience();
        long hold = start(seoyeon, saturday).get("holdId").asLong();
        assertThat(requestPayment(seoyeon, hold, null, 409).get("code").asString()).isEqualTo("SEAT_HOLD_EMPTY");

        seoyeon.send("PUT", seatPath(hold, seats.getFirst()), null, 200);
        jdbcTemplate.update("UPDATE event SET status = 'SALES_PAUSED' WHERE id = ?", eventId);
        assertThat(requestPayment(seoyeon, hold, null, 409).get("code").asString()).isEqualTo("SALES_PAUSED");

        jdbcTemplate.update("UPDATE seat_hold SET expires_at = now() WHERE id = ?", hold);
        assertThat(requestPayment(seoyeon, hold, null, 409).get("code").asString()).isEqualTo("SEAT_HOLD_EXPIRED");
    }

    @Test
    @DisplayName("묶음권은 날짜마다 산 때의 가격이 남고, 합계는 묶음권 가격이다")
    void bundle() throws Exception {
        List<Long> dates = jdbcTemplate.queryForList("SELECT id FROM event_date WHERE event_id = ? ORDER BY id", Long.class, eventId);
        junghoon.send("POST", eventPath + "/bundle-products", Map.of("name", "2일권", "dateIds", dates, "zoneIds", List.of(standing),
                "discountRate", 10), 201);
        Long bundle = jdbcTemplate.queryForObject("SELECT id FROM bundle_product WHERE event_id = ?", Long.class, eventId);
        openSales();
        Browser seoyeon = audience();
        long hold = seoyeon.send("POST", holdsPath(), Map.of("sessionIds", List.of(sunday, saturday), "bundleProductId", bundle), 200)
                .get("holdId").asLong();
        chooseStanding(seoyeon, hold, 1, 200);

        assertThat(requestPayment(seoyeon, hold, null, 201).get("amount").asLong()).isEqualTo(54_000);
        assertThat(jdbcTemplate.queryForList("SELECT session_id FROM booking_ticket_session WHERE event_id = ? AND price = 30000 ORDER BY position",
                Long.class, eventId)).containsExactly(saturday, sunday);
    }

    /** 앞에서부터 좌석을 그만큼 고른 토요일 선점. */
    private long holdSeats(Browser audience, int count) throws Exception {
        long hold = start(audience, saturday).get("holdId").asLong();
        for (long seat : seats.subList(0, count)) {
            audience.send("PUT", seatPath(hold, seat), null, 200);
        }
        return hold;
    }

    private void issueCoupon(String code, int percent, int usageLimit) throws Exception {
        junghoon.send("POST", eventPath + "/coupons", Map.of("code", code, "discount", Map.of("method", "RATE", "value", percent), "usageLimit",
                usageLimit, "onePerPerson", true, "validity", Map.of("startsAt", "2026-01-01T00:00:00+09:00", "endsAt",
                        "2027-05-01T00:00:00+09:00")), 201);
    }

    private static String formPath(long holdId) {
        return "/api/audience/seat-holds/" + holdId + "/payment-form";
    }
}
