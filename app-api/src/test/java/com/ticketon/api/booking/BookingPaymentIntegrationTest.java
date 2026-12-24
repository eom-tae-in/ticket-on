package com.ticketon.api.booking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import com.ticketon.application.payment.port.out.PaymentGatewayPort;
import com.ticketon.domain.payment.GatewayPayment;
import com.ticketon.domain.payment.GatewayPaymentStatus;
import com.ticketon.domain.payment.PaymentApprovalRequest;
import com.ticketon.domain.payment.PaymentGatewayResult;
import com.ticketon.domain.payment.PaymentLookupResult;
import com.ticketon.domain.pricing.Money;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;

/** 결제 업체만 가짜로 두고 승인과 실패를 실제 HTTP 요청으로 돌린다(#74 · #75 완료 조건). Docker가 없는 환경에서는 건너뛴다. */
@DisplayName("결제 승인과 실패 (진짜 PostgreSQL · 실제 서버)")
class BookingPaymentIntegrationTest extends SeatHoldTestSupport {

    private static final String APPROVAL = "/api/audience/bookings/payment-approval";

    @Container
    @ServiceConnection
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    @MockitoBean
    private PaymentGatewayPort paymentGatewayPort;

    @Test
    @DisplayName("4매를 승인하면 티켓 4장이 나오고 자리가 팔리고 내역 한 줄과 완료 메일 · 문자가 남는다")
    void approve() throws Exception {
        openSales();
        Browser seoyeon = audience();
        long hold = holdSeats(seoyeon, 4);
        JsonNode payment = requestPayment(seoyeon, hold, null, 201);
        gatewayApproves();
        long mails = notifications("BOOKING_COMPLETED", "EMAIL");
        long texts = notifications("BOOKING_COMPLETED", "SMS");

        JsonNode paid = approve(seoyeon, payment, 200);

        assertThat(paid.get("status").asString()).isEqualTo("PAID");
        assertThat(count("SELECT count(*) FROM ticket WHERE event_id = ?")).isEqualTo(4);
        assertThat(count("SELECT count(*) FROM seat_stock WHERE event_id = ? AND status = 'SOLD'")).isEqualTo(4);
        assertThat(heldSeats()).isZero();
        assertThat(jdbcTemplate.queryForList("SELECT kind || ' ' || amount FROM payment_history_entry WHERE booking_id = ?", String.class,
                paid.get("bookingId").asLong())).containsExactly("PAYMENT 200000");
        assertThat(notifications("BOOKING_COMPLETED", "EMAIL")).isEqualTo(mails + 1);
        assertThat(notifications("BOOKING_COMPLETED", "SMS")).isEqualTo(texts + 1);
        assertThat(seoyeon.send("GET", "/api/audience/seat-holds/" + hold, null, 409).get("code").asString()).isEqualTo("SEAT_HOLD_COMPLETED");
    }

    @Test
    @DisplayName("두 창에서 함께 승인하거나 새로고침해도 승인은 한 번, 티켓은 한 벌이다")
    void approveTwice() throws Exception {
        openSales();
        Browser seoyeon = audience();
        JsonNode payment = requestPayment(seoyeon, holdSeats(seoyeon, 1), null, 201);
        gatewayApproves();

        List<HttpResponse<String>> answers = atOnce(() -> seoyeon.exchange("POST", APPROVAL, approval(payment)),
                () -> seoyeon.exchange("POST", APPROVAL, approval(payment)));

        assertThat(answers).allMatch(answer -> answer.statusCode() == 200);
        assertThat(approve(seoyeon, payment, 200).get("status").asString()).isEqualTo("PAID");
        verify(paymentGatewayPort, times(1)).approve(any());
        assertThat(count("SELECT count(*) FROM ticket WHERE event_id = ?")).isEqualTo(1);
    }

    @Test
    @DisplayName("금액이 다르면 승인을 요청하지 않는다. 다른 관객의 예매 건은 찾을 수 없다")
    void amountMismatch() throws Exception {
        openSales();
        Browser seoyeon = audience();
        JsonNode payment = requestPayment(seoyeon, holdSeats(seoyeon, 1), null, 201);

        JsonNode refused = seoyeon.send("POST", APPROVAL, Map.of("paymentKey", "toss-key", "bookingNumber",
                payment.get("bookingNumber").asString(), "amount", 100), 409);

        assertThat(refused.get("code").asString()).isEqualTo("PAYMENT_AMOUNT_MISMATCH");
        assertThat(approve(audience(), payment, 404).get("code").asString()).isEqualTo("BOOKING_NOT_FOUND");
        verify(paymentGatewayPort, never()).approve(any());
    }

    @Test
    @DisplayName("한도 초과로 실패하면 자리와 남은 시간이 그대로이고 쿠폰도 돌아와, 다시 결제하면 티켓이 나온다")
    void failThenRetry() throws Exception {
        issueCoupon("SPRING20", 20, 1);
        openSales();
        Browser seoyeon = audience();
        long hold = holdSeats(seoyeon, 1);
        jdbcTemplate.update("UPDATE seat_hold SET expires_at = now() + interval '3 minutes' WHERE id = ?", hold);
        JsonNode first = requestPayment(seoyeon, hold, "SPRING20", 201);
        given(paymentGatewayPort.approve(any())).willReturn(new PaymentGatewayResult.Failure("EXCEED_MAX_CARD_LIMIT", "카드 한도를 넘었습니다."));
        long mails = notifications("PAYMENT_FAILED", "EMAIL");

        JsonNode failed = approve(seoyeon, first, 200);

        assertThat(failed.get("status").asString()).isEqualTo("FAILED");
        assertThat(failed.get("failureMessage").asString()).isEqualTo("카드 한도를 넘었습니다.");
        assertThat(failed.get("seatsHeld").asBoolean()).isTrue();
        assertThat(failed.get("secondsLeft").asLong()).isBetween(165L, 180L);
        assertThat(heldSeats()).isEqualTo(1);
        assertThat(count("SELECT used_count FROM coupon WHERE event_id = ?")).isZero();
        assertThat(notifications("PAYMENT_FAILED", "EMAIL")).isEqualTo(mails + 1);

        gatewayApproves();
        assertThat(approve(seoyeon, requestPayment(seoyeon, hold, "SPRING20", 201), 200).get("status").asString()).isEqualTo("PAID");
        assertThat(count("SELECT used_count FROM coupon WHERE event_id = ?")).isEqualTo(1);
    }

    @Test
    @DisplayName("답이 없거나 승인 금액이 다르면 확인 필요로 남고, 자리를 지킨 채 다시 결제하지 못하게 한다")
    void noResponse() throws Exception {
        openSales();
        Browser seoyeon = audience();
        long hold = holdSeats(seoyeon, 1);
        JsonNode payment = requestPayment(seoyeon, hold, null, 201);
        given(paymentGatewayPort.approve(any())).willReturn(new PaymentGatewayResult.NoResponse("30초 동안 답이 없음"));

        assertThat(approve(seoyeon, payment, 200).get("status").asString()).isEqualTo("NEEDS_CONFIRMATION");
        assertThat(requestPayment(seoyeon, hold, null, 409).get("code").asString()).isEqualTo("PAYMENT_BEING_CONFIRMED");
        assertThat(reportFailure(seoyeon, payment, "REJECT_CARD_COMPANY").get("status").asString()).isEqualTo("NEEDS_CONFIRMATION");
        assertThat(heldSeats()).isEqualTo(1);
    }

    @Test
    @DisplayName("결제창을 닫으면 예매 건과 자리가 그대로이고, 카드 인증에 실패하면 예매 건만 끝난다")
    void windowClosedOrRejected() throws Exception {
        openSales();
        Browser seoyeon = audience();
        JsonNode payment = requestPayment(seoyeon, holdSeats(seoyeon, 1), null, 201);

        JsonNode closed = reportFailure(seoyeon, payment, "PAY_PROCESS_CANCELED");
        assertThat(closed.get("status").asString()).isEqualTo("AWAITING_PAYMENT");
        assertThat(closed.get("secondsLeft").asLong()).isBetween(400L, 420L);

        JsonNode rejected = reportFailure(seoyeon, payment, "REJECT_CARD_COMPANY");
        assertThat(rejected.get("status").asString()).isEqualTo("FAILED");
        assertThat(rejected.get("seatsHeld").asBoolean()).isTrue();
        assertThat(heldSeats()).isEqualTo(1);
    }

    @Test
    @DisplayName("승인에 실패했는데 그 사이 결제 시간이 끝났으면 자리를 푼다")
    void failAfterTimeOver() throws Exception {
        openSales();
        Browser seoyeon = audience();
        long hold = holdSeats(seoyeon, 1);
        JsonNode payment = requestPayment(seoyeon, hold, null, 201);
        jdbcTemplate.update("UPDATE seat_hold SET expires_at = now() WHERE id = ?", hold);
        given(paymentGatewayPort.approve(any())).willReturn(new PaymentGatewayResult.Failure("EXCEED_MAX_CARD_LIMIT", "카드 한도를 넘었습니다."));

        JsonNode failed = approve(seoyeon, payment, 200);

        assertThat(failed.get("seatsHeld").asBoolean()).isFalse();
        assertThat(heldSeats()).isZero();
    }

    @Test
    @DisplayName("이미 산 티켓도 1인 총 매수에 든다 — 토요일 4매를 산 관객은 토요일을 더 고르지 못하고 일요일은 고른다")
    void boughtTicketsCount() throws Exception {
        openSales();
        Browser seoyeon = audience();
        JsonNode payment = requestPayment(seoyeon, holdSeats(seoyeon, 4), null, 201);
        gatewayApproves();
        approve(seoyeon, payment, 200);

        long again = start(seoyeon, saturday).get("holdId").asLong();
        JsonNode refused = seoyeon.send("PUT", seatPath(again, seats.getLast()), null, 409);

        assertThat(refused.get("code").asString()).isEqualTo("TICKETS_PER_PERSON_EXCEEDED_ON_DATE");
        long otherDay = start(seoyeon, sunday).get("holdId").asLong();
        seoyeon.send("PUT", seatPath(otherDay, seats.getLast()), null, 200);
    }

    @Test
    @DisplayName("수량형은 산 수만큼 판매 수로 옮겨 간다")
    void quantity() throws Exception {
        openSales();
        Browser seoyeon = audience();
        long hold = start(seoyeon, saturday).get("holdId").asLong();
        chooseStanding(seoyeon, hold, 2, 200);
        JsonNode payment = requestPayment(seoyeon, hold, null, 201);
        gatewayApproves();

        approve(seoyeon, payment, 200);

        assertThat(heldCount(saturday)).isZero();
        assertThat(count("SELECT sum(sold_count) FROM quantity_zone_stock WHERE event_id = ?")).isEqualTo(2);
    }

    @Test
    @DisplayName("답이 없던 결제가 승인돼 있으면 웹훅이 티켓을 발급하고, 웹훅이 여러 번 와도 한 벌이다")
    void webhookCompletes() throws Exception {
        openSales();
        Browser seoyeon = audience();
        JsonNode payment = unansweredPayment(seoyeon, holdSeats(seoyeon, 2));
        given(paymentGatewayPort.findByOrderId(any())).willReturn(found(payment, GatewayPaymentStatus.APPROVED));

        atOnce(() -> webhook(payment), () -> webhook(payment));
        assertThat(webhook(payment).statusCode()).isEqualTo(200);

        assertThat(approve(seoyeon, payment, 200).get("status").asString()).isEqualTo("PAID");
        assertThat(count("SELECT count(*) FROM ticket WHERE event_id = ? AND cancelled_at IS NULL")).isEqualTo(2);
        assertThat(count("SELECT count(*) FROM payment_history_entry e JOIN booking b ON b.id = e.booking_id WHERE b.event_id = ?")).isEqualTo(1);
    }

    @Test
    @DisplayName("승인되지 않았으면 결제 실패로 끝내고, 업체가 모른다고 하면 10분까지 기다린다. 없는 예매번호의 웹훅은 무시한다")
    void webhookFails() throws Exception {
        openSales();
        Browser seoyeon = audience();
        JsonNode payment = unansweredPayment(seoyeon, holdSeats(seoyeon, 1));
        given(paymentGatewayPort.findByOrderId(any())).willReturn(new PaymentLookupResult.NotFound());
        webhook(payment);
        assertThat(approve(seoyeon, payment, 200).get("status").asString()).isEqualTo("NEEDS_CONFIRMATION");

        given(paymentGatewayPort.findByOrderId(any())).willReturn(found(payment, GatewayPaymentStatus.NOT_APPROVED));
        webhook(payment);

        JsonNode failed = approve(seoyeon, payment, 200);
        assertThat(failed.get("status").asString()).isEqualTo("FAILED");
        assertThat(failed.get("seatsHeld").asBoolean()).isTrue();
        assertThat(webhook("000000000000").statusCode()).isEqualTo(200);
    }

    @Test
    @DisplayName("승인은 났는데 자리를 확정할 수 없으면 전액 환불하고, 티켓은 결제 오류 환불로 취소되고, 사과 메일이 간다")
    void refundsWhenSeatsLost() throws Exception {
        issueCoupon("SPRING20", 20, 10);
        openSales();
        Browser seoyeon = audience();
        long hold = holdSeats(seoyeon, 2);
        JsonNode payment = requestPayment(seoyeon, hold, "SPRING20", 201);
        jdbcTemplate.update("UPDATE seat_stock SET status = 'AVAILABLE', hold_id = NULL WHERE seat_id = ?", seats.getFirst());
        gatewayApproves();
        given(paymentGatewayPort.cancel(any())).willReturn(new PaymentGatewayResult.NoResponse("시간 초과"));
        assertThat(approve(seoyeon, payment, 200).get("status").asString()).isEqualTo("NEEDS_CONFIRMATION");

        given(paymentGatewayPort.findByOrderId(any())).willReturn(found(payment, GatewayPaymentStatus.APPROVED));
        given(paymentGatewayPort.cancel(any())).willReturn(new PaymentGatewayResult.Success(payment(payment, GatewayPaymentStatus.CANCELLED)));
        long mails = notifications("CANCELLATION_REFUNDED", "EMAIL");
        webhook(payment);
        webhook(payment);

        JsonNode refunded = approve(seoyeon, payment, 200);
        assertThat(refunded.get("status").asString()).isEqualTo("PAID");
        assertThat(refunded.get("refundedForError").asBoolean()).isTrue();
        assertThat(count("SELECT count(*) FROM ticket WHERE event_id = ? AND cancellation_reason = 'PAYMENT_ERROR_REFUND'")).isEqualTo(2);
        assertThat(jdbcTemplate.queryForList("SELECT kind || ' ' || amount FROM payment_history_entry WHERE booking_id = ? ORDER BY id",
                String.class, refunded.get("bookingId").asLong())).containsExactly("PAYMENT 80000", "REFUND 80000");
        assertThat(heldSeats()).isZero();
        assertThat(count("SELECT used_count FROM coupon WHERE event_id = ?")).isZero();
        assertThat(notifications("CANCELLATION_REFUNDED", "EMAIL")).isEqualTo(mails + 1);
    }

    /** 승인을 요청했는데 답을 받지 못한 결제. */
    private JsonNode unansweredPayment(Browser audience, long hold) throws Exception {
        JsonNode payment = requestPayment(audience, hold, null, 201);
        given(paymentGatewayPort.approve(any())).willReturn(new PaymentGatewayResult.NoResponse("30초 동안 답이 없음"));
        assertThat(approve(audience, payment, 200).get("status").asString()).isEqualTo("NEEDS_CONFIRMATION");
        return payment;
    }

    private static PaymentLookupResult found(JsonNode payment, GatewayPaymentStatus status) {
        return new PaymentLookupResult.Found(payment(payment, status));
    }

    private static GatewayPayment payment(JsonNode payment, GatewayPaymentStatus status) {
        Money amount = Money.of(payment.get("amount").asLong());
        String bookingNumber = payment.get("bookingNumber").asString();
        return new GatewayPayment("toss-" + bookingNumber, bookingNumber, status, amount,
                status == GatewayPaymentStatus.CANCELLED ? Money.ZERO : amount);
    }

    private HttpResponse<String> webhook(JsonNode payment) throws Exception {
        return webhook(payment.get("bookingNumber").asString());
    }

    /** 토스 서버처럼 쿠키도 CSRF 토큰도 없이 보낸다. */
    private HttpResponse<String> webhook(String orderId) throws Exception {
        String body = "{\"eventType\":\"PAYMENT_STATUS_CHANGED\",\"createdAt\":\"2027-03-01T20:00:00\",\"data\":{\"orderId\":\"" + orderId
                + "\",\"status\":\"DONE\"}}";
        try (HttpClient toss = HttpClient.newHttpClient()) {
            return toss.send(HttpRequest.newBuilder(uri("/api/webhooks/toss")).header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString());
        }
    }

    /** 요청한 금액 그대로 승인한다. */
    private void gatewayApproves() {
        given(paymentGatewayPort.approve(any())).willAnswer(call -> {
            PaymentApprovalRequest request = call.getArgument(0);
            Money amount = request.amount();
            return new PaymentGatewayResult.Success(
                    new GatewayPayment(request.paymentKey(), request.orderId(), GatewayPaymentStatus.APPROVED, amount, amount));
        });
    }

    private static Map<String, Object> approval(JsonNode payment) {
        String bookingNumber = payment.get("bookingNumber").asString();
        return Map.of("paymentKey", "toss-" + bookingNumber, "bookingNumber", bookingNumber, "amount", payment.get("amount").asLong());
    }

    private static JsonNode approve(Browser audience, JsonNode payment, int expectedStatus) throws Exception {
        return audience.send("POST", APPROVAL, approval(payment), expectedStatus);
    }

    private static JsonNode reportFailure(Browser audience, JsonNode payment, String code) throws Exception {
        return audience.send("POST", "/api/audience/bookings/payment-failure", Map.of("bookingNumber", payment.get("bookingNumber").asString(),
                "code", code, "message", "카드사에서 거절했습니다."), 200);
    }

    private long notifications(String kind, String channel) {
        Long sent = jdbcTemplate.queryForObject("SELECT count(*) FROM notification_send_record WHERE kind = ? AND channel = ?", Long.class, kind,
                channel);
        assertThat(sent).isNotNull();
        return sent;
    }
}
