package com.ticketon.api.booking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import com.ticketon.domain.payment.GatewayPayment;
import com.ticketon.domain.payment.GatewayPaymentStatus;
import com.ticketon.domain.payment.PaymentCancelRequest;
import com.ticketon.domain.payment.PaymentGatewayResult;
import com.ticketon.domain.pricing.Money;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;

/** 결제 업체만 가짜로 두고 관객의 취소를 화면부터 환불까지 돌린다(#79 완료 조건). Docker가 없는 환경에서는 건너뛴다. */
@DisplayName("관객 취소 (진짜 PostgreSQL · 실제 서버)")
class TicketCancellationIntegrationTest extends BoughtTicketsTestSupport {

    @Container
    @ServiceConnection
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    @Test
    @DisplayName("4매 중 2매를 취소하면 그만큼 바로 환불되고, 자리는 다시 팔리고, 쓴 쿠폰은 돌아오지 않는다")
    void partOfBooking() throws Exception {
        issueCoupon("SPRING20", 20, 10);
        openSales();
        Browser seoyeon = audience();
        long booking = buyWithCoupon(seoyeon, holdSeats(seoyeon, 4), "SPRING20");
        gatewayRefunds();

        JsonNode choices = form(seoyeon).get("bookings").get(0).get("choices");
        assertThat(choices.valueStream().map(choice -> choice.get("label").asString()))
                .containsExactly("R석 1열 1번", "R석 1열 2번", "R석 1열 3번", "R석 1열 4번");
        assertThat(choices.get(0).get("tickets").get(0).get("refundAmount").asLong()).isEqualTo(40_000);

        JsonNode result = cancel(seoyeon, 80_000, 200, choice(choices.get(0), 1), choice(choices.get(1), 1));

        assertThat(result.get("bookings")).hasSize(1);
        assertThat(result.get("bookings").get(0).get("refundAmount").asLong()).isEqualTo(80_000);
        PaymentCancelRequest request = refundRequests(1).getFirst();
        assertThat(request.amount()).isEqualTo(Money.of(80_000));
        assertThat(request.paymentKey()).startsWith("toss-");
        assertThat(count("SELECT count(*) FROM seat_stock WHERE event_id = ? AND status = 'SOLD'")).isEqualTo(2);
        assertThat(count("SELECT used_count FROM coupon WHERE event_id = ?")).isEqualTo(1);
        JsonNode history = seoyeon.send("GET", "/api/audience/bookings/" + booking + "/payment-history", null, 200);
        assertThat(history.get("netPaidAmount").asLong()).isEqualTo(80_000);
        assertThat(history.get("entries")).hasSize(2);
        assertThat(openRefunds()).isZero();
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM notification_send_record WHERE kind = 'CANCELLATION_REFUNDED'",
                Long.class)).isPositive();

        Browser friend = audience();
        holdSeats(friend, 2);
        assertThat(heldSeats()).isEqualTo(2);
    }

    @Test
    @DisplayName("예매 두 건을 함께 취소하면 환불이 건별로 두 번 나가고, 전체를 취소한 건의 쿠폰은 돌아온다")
    void twoBookings() throws Exception {
        issueCoupon("SPRING20", 20, 10);
        openSales();
        Browser seoyeon = audience();
        buyWithCoupon(seoyeon, holdSeats(seoyeon, 1), "SPRING20");
        long hold = start(seoyeon, sunday).get("holdId").asLong();
        chooseStanding(seoyeon, hold, 3, 200);
        buy(seoyeon, hold);
        gatewayRefunds();

        JsonNode bookings = form(seoyeon).get("bookings");
        JsonNode standingChoice = bookings.get(1).get("choices").get(0);
        assertThat(bookings.get(1).get("choices")).hasSize(1);
        assertThat(standingChoice.get("byQuantity").asBoolean()).isTrue();
        assertThat(standingChoice.get("label").asString()).isEqualTo("스탠딩");
        assertThat(standingChoice.get("tickets")).hasSize(3);

        cancel(seoyeon, 100_000, 200, choice(bookings.get(0).get("choices").get(0), 1), choice(standingChoice, 2));

        assertThat(refundRequests(2)).extracting(PaymentCancelRequest::amount).containsExactly(Money.of(40_000), Money.of(60_000));
        assertThat(refundRequests(2)).extracting(PaymentCancelRequest::idempotencyKey).doesNotHaveDuplicates();
        assertThat(count("SELECT used_count FROM coupon WHERE event_id = ?")).isZero();
        assertThat(jdbcTemplate.queryForObject("SELECT sold_count FROM quantity_zone_stock WHERE session_id = ? AND zone_id = ?", Integer.class,
                sunday, standing)).isEqualTo(1);
        assertThat(form(seoyeon).get("bookings")).hasSize(1);
    }

    @Test
    @DisplayName("결제 업체가 답하지 않아도 취소는 끝나고, 돌려줄 돈은 남는다")
    void gatewaySilent() throws Exception {
        openSales();
        Browser seoyeon = audience();
        buy(seoyeon, holdSeats(seoyeon, 1));
        given(paymentGatewayPort.cancel(any())).willReturn(new PaymentGatewayResult.NoResponse("시간 초과"));

        cancel(seoyeon, 50_000, 200, choice(firstChoice(seoyeon), 1));

        assertThat(openRefunds()).isEqualTo(1);
        assertThat(count("SELECT count(*) FROM seat_stock WHERE event_id = ? AND status = 'SOLD'")).isZero();
    }

    @Test
    @DisplayName("판매가 중단된 동안에도 취소할 수 있다")
    void whilePaused() throws Exception {
        openSales();
        Browser seoyeon = audience();
        buy(seoyeon, holdSeats(seoyeon, 1));
        gatewayRefunds();
        junghoon.send("POST", eventPath + "/sales/pause", Map.of("reason", "좌석 배치를 고치는 중입니다."), 200);

        cancel(seoyeon, 50_000, 200, choice(firstChoice(seoyeon), 1));

        refundRequests(1);
    }

    @Test
    @DisplayName("환불액이 화면과 다르거나, 남의 티켓이거나, 매수가 넘치면 아무것도 취소하지 않는다")
    void nothingCancelled() throws Exception {
        openSales();
        Browser seoyeon = audience();
        buy(seoyeon, holdSeats(seoyeon, 2));
        Browser friend = audience();
        long hold = start(friend, saturday).get("holdId").asLong();
        chooseStanding(friend, hold, 1, 200);
        buy(friend, hold);
        JsonNode mine = firstChoice(seoyeon);

        assertThat(cancel(seoyeon, 49_000, 409, choice(mine, 1)).get("code").asString()).isEqualTo("CANCELLATION_REFUND_CHANGED");
        assertThat(cancel(seoyeon, 80_000, 409, choice(mine, 1), choice(firstChoice(friend), 1)).get("code").asString())
                .isEqualTo("CANCELLATION_CHOICE_OUTDATED");
        assertThat(cancel(seoyeon, 100_000, 409, choice(mine, 2)).get("code").asString()).isEqualTo("CANCELLATION_CHOICE_OUTDATED");
        assertThat(cancel(seoyeon, 100_000, 409, choice(mine, 1), choice(mine, 1)).get("code").asString())
                .isEqualTo("CANCELLATION_CHOICE_OUTDATED");

        assertThat(count("SELECT count(*) FROM ticket WHERE event_id = ? AND cancelled_at IS NOT NULL")).isZero();
        verify(paymentGatewayPort, never()).cancel(any());
    }

    @Test
    @DisplayName("공연이 시작됐으면 까닭을 보이고 취소를 거절한다")
    void closed() throws Exception {
        openSales();
        Browser seoyeon = audience();
        buy(seoyeon, holdSeats(seoyeon, 1));
        jdbcTemplate.update("UPDATE event_date SET calendar_date = '2026-05-08' WHERE id = (SELECT date_id FROM event_session WHERE id = ?)",
                saturday);

        JsonNode choice = firstChoice(seoyeon);
        assertThat(choice.get("tickets")).isEmpty();
        assertThat(choice.get("refusalMessage").asString()).isEqualTo("취소할 수 있는 기한이 지났습니다.");
        assertThat(cancel(seoyeon, 50_000, 409, choice(choice, 1)).get("code").asString()).isEqualTo("CANCELLATION_CLOSED");
    }

    @Test
    @DisplayName("같은 티켓을 동시에 두 번 취소해도 한 번만 환불한다")
    void twiceAtOnce() throws Exception {
        openSales();
        Browser seoyeon = audience();
        buy(seoyeon, holdSeats(seoyeon, 1));
        gatewayRefunds();
        Map<String, Object> body = body(50_000, choice(firstChoice(seoyeon), 1));

        List<HttpResponse<String>> answers = atOnce(() -> seoyeon.exchange("POST", cancellationPath(), body),
                () -> seoyeon.exchange("POST", cancellationPath(), body));

        assertThat(answers).extracting(HttpResponse::statusCode).containsExactlyInAnyOrder(200, 409);
        refundRequests(1);
    }

    private long buyWithCoupon(Browser audience, long holdId, String couponCode) throws Exception {
        gatewayApproves();
        return approve(audience, requestPayment(audience, holdId, couponCode, 201), 200).get("bookingId").asLong();
    }

    private void gatewayRefunds() {
        given(paymentGatewayPort.cancel(any())).willAnswer(call -> {
            PaymentCancelRequest request = call.getArgument(0);
            return new PaymentGatewayResult.Success(new GatewayPayment(request.paymentKey(), "주문", GatewayPaymentStatus.CANCELLED,
                    request.amount(), Money.ZERO));
        });
    }

    private List<PaymentCancelRequest> refundRequests(int count) {
        ArgumentCaptor<PaymentCancelRequest> requests = ArgumentCaptor.forClass(PaymentCancelRequest.class);
        verify(paymentGatewayPort, times(count)).cancel(requests.capture());
        return requests.getAllValues();
    }

    private long openRefunds() {
        return count("SELECT count(*) FROM payment_refund JOIN booking ON booking.id = booking_id WHERE event_id = ? AND completed_at IS NULL");
    }

    private JsonNode form(Browser audience) throws Exception {
        return audience.send("GET", cancellationPath(), null, 200);
    }

    private JsonNode firstChoice(Browser audience) throws Exception {
        return form(audience).get("bookings").get(0).get("choices").get(0);
    }

    @SafeVarargs
    private JsonNode cancel(Browser audience, long expectedReturnAmount, int expectedStatus, Map<String, Object>... choices) throws Exception {
        return audience.send("POST", cancellationPath(), body(expectedReturnAmount, choices), expectedStatus);
    }

    @SafeVarargs
    private static Map<String, Object> body(long expectedReturnAmount, Map<String, Object>... choices) {
        return Map.of("choices", List.of(choices), "expectedReturnAmount", expectedReturnAmount);
    }

    private static Map<String, Object> choice(JsonNode choice, int count) {
        return Map.of("ticketId", choice.get("ticketId").asLong(), "count", count);
    }

    private String cancellationPath() {
        return "/api/audience/events/" + publicAddress + "/cancellation";
    }
}
