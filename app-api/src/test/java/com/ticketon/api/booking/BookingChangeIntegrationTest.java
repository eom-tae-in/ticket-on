package com.ticketon.api.booking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willReturn;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import com.ticketon.domain.payment.GatewayPayment;
import com.ticketon.domain.payment.GatewayPaymentStatus;
import com.ticketon.domain.payment.PaymentCancelRequest;
import com.ticketon.domain.payment.PaymentGatewayResult;
import com.ticketon.domain.pricing.Money;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;

/** 결제 업체만 가짜로 두고 관객의 변경을 티켓 고르기부터 환불까지 돌린다(#81 완료 조건). Docker가 없는 환경에서는 건너뛴다. */
@DisplayName("예매 변경 (진짜 PostgreSQL · 실제 서버)")
class BookingChangeIntegrationTest extends BoughtTicketsTestSupport {

    @Container
    @ServiceConnection
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    @BeforeEach
    void gatewayRefunds() {
        given(paymentGatewayPort.cancel(any())).willAnswer(call -> {
            PaymentCancelRequest request = call.getArgument(0);
            return new PaymentGatewayResult.Success(new GatewayPayment(request.paymentKey(), "주문", GatewayPaymentStatus.CANCELLED,
                    request.amount(), Money.ZERO));
        });
    }

    @Test
    @DisplayName("2매를 함께 바꾸면 기존 두 장이 취소되고 새 두 장이 나오고, 내역에 환불과 결제가 따로 남고, 쓴 쿠폰은 따라온다")
    void twoTicketsAtOnce() throws Exception {
        issueCoupon("SPRING20", 20, 10);
        openSales();
        Browser seoyeon = audience();
        long hold = holdSeats(seoyeon, 2);
        gatewayApproves();
        long booking = approve(seoyeon, requestPayment(seoyeon, hold, "SPRING20", 201), 200).get("bookingId").asLong();

        long changeHold = startChange(seoyeon, booking, sunday, 200).get("holdId").asLong();
        chooseStanding(seoyeon, changeHold, 2, 200);
        JsonNode preview = seoyeon.send("GET", changePath(changeHold), null, 200);
        assertThat(preview.get("tickets").get(0).get("currentLabel").asString()).isEqualTo("R석 1열 1번");
        assertThat(preview.get("tickets").get(0).get("newLabel").asString()).isEqualTo("스탠딩");
        assertThat(preview.get("refundAmount").asLong()).isEqualTo(80_000);
        assertThat(preview.get("paymentAmount").asLong()).isEqualTo(48_000);
        assertThat(preview.get("returnedToAudience").asLong()).isEqualTo(32_000);
        assertThat(preview.get("additionalPayment").asLong()).isZero();
        assertThat(soldSeats()).isEqualTo(2);

        JsonNode approved = approve(seoyeon, requestChange(seoyeon, changeHold, preview, 201), 200);

        assertThat(approved.get("change").asBoolean()).isTrue();
        assertThat(approved.get("status").asString()).isEqualTo("PAID");
        assertThat(approved.get("bookingId").asLong()).isEqualTo(booking);
        assertThat(tickets("cancelled_at IS NOT NULL AND cancellation_reason = 'SEAT_CHANGE'")).isEqualTo(2);
        assertThat(jdbcTemplate.queryForList("SELECT sequence FROM ticket WHERE parent_kind = 'BOOKING' AND parent_id = ? AND cancelled_at IS NULL ORDER BY sequence",
                Integer.class, booking)).containsExactly(3, 4);
        assertThat(soldSeats()).isZero();
        assertThat(soldStanding()).isEqualTo(2);
        assertThat(heldCount(sunday)).isZero();
        assertThat(refundRequests(1).getFirst().amount()).isEqualTo(Money.of(80_000));
        JsonNode history = seoyeon.send("GET", "/api/audience/bookings/" + booking + "/payment-history", null, 200);
        assertThat(history.get("entries")).hasSize(3);
        assertThat(history.get("netPaidAmount").asLong()).isEqualTo(48_000);
        assertThat(count("SELECT used_count FROM coupon WHERE event_id = ?")).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM notification_send_record WHERE kind = 'BOOKING_CHANGED'", Long.class))
                .isPositive();
        assertThat(seoyeon.send("GET", "/api/audience/bookings", null, 200).toString()).doesNotContain("\"bookingId\":" + changeRow(changeHold));

        approve(seoyeon, Map.of("paymentKey", "toss-" + numberOf(changeHold), "bookingNumber", numberOf(changeHold), "amount", 48_000));
        refundRequests(1);
    }

    @Test
    @DisplayName("바꾼 티켓을 취소하면 새 결제에서 환불하고, 남은 티켓은 처음 결제에서 환불한다")
    void cancelAfterChange() throws Exception {
        openSales();
        Browser seoyeon = audience();
        long booking = buy(seoyeon, holdSeats(seoyeon, 2));
        JsonNode original = changeForm(seoyeon, booking).get("tickets");
        long changeHold = startChange(seoyeon, booking, saturday, 200, original.get(0).get("ticketId").asLong()).get("holdId").asLong();
        seoyeon.send("PUT", seatPath(changeHold, seats.get(5)), null, 200);
        approve(seoyeon, requestChange(seoyeon, changeHold, seoyeon.send("GET", changePath(changeHold), null, 200), 201), 200);

        String cancellation = "/api/audience/events/" + publicAddress + "/cancellation";
        List<Map<String, Object>> choices = new ArrayList<>();
        for (JsonNode choice : seoyeon.send("GET", cancellation, null, 200).get("bookings").get(0).get("choices")) {
            choices.add(Map.of("ticketId", choice.get("ticketId").asLong(), "count", 1));
        }
        seoyeon.send("POST", cancellation, Map.of("choices", choices, "expectedReturnAmount", 100_000), 200);

        List<PaymentCancelRequest> requests = refundRequests(3);
        String changeKey = "toss-" + numberOf(changeHold);
        assertThat(requests).extracting(PaymentCancelRequest::amount).containsOnly(Money.of(50_000));
        assertThat(requests.subList(1, 3)).extracting(PaymentCancelRequest::paymentKey)
                .containsExactlyInAnyOrder(changeKey, requests.getFirst().paymentKey()).doesNotHaveDuplicates();
        assertThat(soldSeats()).isZero();
    }

    @Test
    @DisplayName("새 결제가 실패하면 기존 티켓은 그대로이고, 잡은 자리에서 다시 결제할 수 있다")
    void paymentFails() throws Exception {
        openSales();
        Browser seoyeon = audience();
        long booking = buy(seoyeon, holdSeats(seoyeon, 1));
        long changeHold = startChange(seoyeon, booking, sunday, 200).get("holdId").asLong();
        chooseStanding(seoyeon, changeHold, 1, 200);
        JsonNode preview = seoyeon.send("GET", changePath(changeHold), null, 200);
        willReturn(new PaymentGatewayResult.Failure("EXCEED_MAX_AMOUNT", "한도 초과")).given(paymentGatewayPort).approve(any());

        JsonNode failed = approve(seoyeon, requestChange(seoyeon, changeHold, preview, 201), 200);

        assertThat(failed.get("status").asString()).isEqualTo("FAILED");
        assertThat(failed.get("seatsHeld").asBoolean()).isTrue();
        assertThat(tickets("cancelled_at IS NULL")).isEqualTo(1);
        assertThat(soldSeats()).isEqualTo(1);
        verify(paymentGatewayPort, never()).cancel(any());

        gatewayApproves();
        approve(seoyeon, requestChange(seoyeon, changeHold, preview, 201), 200);
        assertThat(tickets("cancelled_at IS NULL")).isEqualTo(1);
        assertThat(soldSeats()).isZero();
    }

    @Test
    @DisplayName("승인은 났는데 바꿀 티켓이 그 사이 취소됐으면 새 결제만 전액 환불하고 새 티켓을 내지 않는다")
    void ticketCancelledMeanwhile() throws Exception {
        openSales();
        Browser seoyeon = audience();
        long booking = buy(seoyeon, holdSeats(seoyeon, 1));
        long changeHold = startChange(seoyeon, booking, sunday, 200).get("holdId").asLong();
        chooseStanding(seoyeon, changeHold, 1, 200);
        JsonNode payment = requestChange(seoyeon, changeHold, seoyeon.send("GET", changePath(changeHold), null, 200), 201);
        String cancellation = "/api/audience/events/" + publicAddress + "/cancellation";
        long ticket = seoyeon.send("GET", cancellation, null, 200).get("bookings").get(0).get("choices").get(0).get("ticketId").asLong();
        seoyeon.send("POST", cancellation, Map.of("choices", List.of(Map.of("ticketId", ticket, "count", 1)), "expectedReturnAmount", 50_000),
                200);

        JsonNode refunded = approve(seoyeon, payment, 200);

        assertThat(refunded.get("refundedForError").asBoolean()).isTrue();
        assertThat(refundRequests(2)).extracting(PaymentCancelRequest::amount).containsExactly(Money.of(50_000), Money.of(30_000));
        assertThat(tickets("cancelled_at IS NULL")).isZero();
        assertThat(heldCount(sunday)).isZero();
        assertThat(soldStanding()).isZero();
    }

    @Test
    @DisplayName("새 자리를 확정할 수 없으면 새 결제만 전액 환불하고 기존 티켓은 그대로다")
    void seatsLost() throws Exception {
        openSales();
        Browser seoyeon = audience();
        long booking = buy(seoyeon, holdSeats(seoyeon, 1));
        long changeHold = startChange(seoyeon, booking, saturday, 200).get("holdId").asLong();
        seoyeon.send("PUT", seatPath(changeHold, seats.get(5)), null, 200);
        JsonNode payment = requestChange(seoyeon, changeHold, seoyeon.send("GET", changePath(changeHold), null, 200), 201);
        jdbcTemplate.update("UPDATE seat_stock SET status = 'AVAILABLE', hold_id = NULL WHERE seat_id = ? AND session_id = ?", seats.get(5),
                saturday);

        JsonNode refunded = approve(seoyeon, payment, 200);

        assertThat(refunded.get("refundedForError").asBoolean()).isTrue();
        assertThat(refundRequests(1).getFirst().paymentKey()).isEqualTo("toss-" + payment.get("bookingNumber").asString());
        assertThat(tickets("cancelled_at IS NULL")).isEqualTo(1);
        assertThat(soldSeats()).isEqualTo(1);
    }

    @Test
    @DisplayName("판매 중단 중이면 취소는 된다고 알리며 거절하고, 예매가 끝났으면 기한이 지났다고 거절한다")
    void pausedOrClosed() throws Exception {
        openSales();
        Browser seoyeon = audience();
        long booking = buy(seoyeon, holdSeats(seoyeon, 1));
        long ticket = changeForm(seoyeon, booking).get("tickets").get(0).get("ticketId").asLong();
        assertThat(changeForm(seoyeon, booking).get("sessions")).hasSize(2);
        junghoon.send("POST", eventPath + "/sales/pause", Map.of("reason", "좌석 배치를 고치는 중입니다."), 200);

        JsonNode paused = startChange(seoyeon, booking, sunday, 409, ticket);
        assertThat(paused.get("code").asString()).isEqualTo("CHANGE_SALES_PAUSED");
        assertThat(paused.get("message").asString()).isEqualTo("현재 판매가 중단되어 변경할 수 없습니다. 취소는 가능합니다.");
        assertThat(changeForm(seoyeon, booking).get("sessions")).isEmpty();

        jdbcTemplate.update("UPDATE event_date SET calendar_date = '2026-05-08' WHERE id = (SELECT date_id FROM event_session WHERE id = ?)",
                saturday);
        assertThat(changeForm(seoyeon, booking).get("tickets").get(0).get("refusalMessage").asString()).isEqualTo("변경할 수 있는 기한이 지났습니다.");
        assertThat(startChange(seoyeon, booking, sunday, 409, ticket).get("code").asString()).isEqualTo("CHANGE_CLOSED");
    }

    @Test
    @DisplayName("장수가 다르거나, 금액이 화면과 다르거나, 남의 티켓이면 거절한다. 변경 선점으로 새 예매를 결제할 수 없다")
    void refusals() throws Exception {
        openSales();
        Browser seoyeon = audience();
        long booking = buy(seoyeon, holdSeats(seoyeon, 2));
        Browser friend = audience();
        assertThat(friend.send("GET", formPath(booking), null, 404).get("code").asString()).isEqualTo("BOOKING_NOT_FOUND");

        JsonNode started = startChange(seoyeon, booking, sunday, 200);
        long changeHold = started.get("holdId").asLong();
        assertThat(started.get("maxTickets").asInt()).isEqualTo(2);
        assertThat(started.get("changedBookingId").asLong()).isEqualTo(booking);
        chooseStanding(seoyeon, changeHold, 1, 200);
        assertThat(seoyeon.send("GET", changePath(changeHold), null, 409).get("code").asString()).isEqualTo("CHANGE_TICKET_COUNT_DIFFERS");
        chooseStanding(seoyeon, changeHold, 2, 200);
        assertThat(seoyeon.send("POST", changePath(changeHold), Map.of("agreedConsents", List.of("CANCELLATION_POLICY"), "expectedRefundAmount",
                100_000, "expectedPaymentAmount", 59_000), 409).get("code").asString()).isEqualTo("CHANGE_AMOUNT_CHANGED");
        assertThat(requestPayment(seoyeon, changeHold, null, 404).get("code").asString()).isEqualTo("SEAT_HOLD_NOT_FOUND");
        assertThat(seoyeon.send("GET", "/api/audience/seat-holds/" + changeHold + "/payment-form", null, 404).get("code").asString())
                .isEqualTo("SEAT_HOLD_NOT_FOUND");
        long mine = changeForm(seoyeon, booking).get("tickets").get(0).get("ticketId").asLong();
        long friendBooking = buyStanding(friend);
        assertThat(startChange(friend, friendBooking, sunday, 409, mine).get("code").asString()).isEqualTo("CHANGE_CHOICE_OUTDATED");
    }

    @Test
    @DisplayName("묶음권은 바꿀 수 없다고 알리며 거절한다")
    void bundle() throws Exception {
        List<Long> dates = jdbcTemplate.queryForList("SELECT id FROM event_date WHERE event_id = ? ORDER BY calendar_date", Long.class, eventId);
        junghoon.send("POST", eventPath + "/bundle-products", Map.of("name", "2일권", "dateIds", dates, "zoneIds", List.of(standing),
                "discountRate", 10), 201);
        long bundle = count("SELECT id FROM bundle_product WHERE event_id = ?");
        openSales();
        Browser seoyeon = audience();
        long hold = seoyeon.send("POST", holdsPath(), Map.of("sessionIds", List.of(saturday, sunday), "bundleProductId", bundle), 200)
                .get("holdId").asLong();
        chooseStanding(seoyeon, hold, 1, 200);
        long booking = buy(seoyeon, hold);

        JsonNode ticket = changeForm(seoyeon, booking).get("tickets").get(0);

        assertThat(ticket.get("refusalMessage").asString()).isEqualTo("묶음권은 변경할 수 없습니다. 취소는 가능합니다.");
        assertThat(ticket.get("refund").isNull()).isTrue();
        assertThat(startChange(seoyeon, booking, sunday, 409).get("code").asString()).isEqualTo("BUNDLE_NOT_CHANGEABLE");
    }

    private long buyStanding(Browser audience) throws Exception {
        long hold = start(audience, saturday).get("holdId").asLong();
        chooseStanding(audience, hold, 1, 200);
        return buy(audience, hold);
    }

    private JsonNode changeForm(Browser audience, long bookingId) throws Exception {
        return audience.send("GET", formPath(bookingId), null, 200);
    }

    /** 티켓을 고르지 않으면 그 예매 건의 티켓 전부를 바꾼다. */
    private JsonNode startChange(Browser audience, long bookingId, long sessionId, int expectedStatus, Long... ticketIds) throws Exception {
        List<Long> chosen = new ArrayList<>(List.of(ticketIds));
        if (chosen.isEmpty()) {
            changeForm(audience, bookingId).get("tickets").forEach(ticket -> chosen.add(ticket.get("ticketId").asLong()));
        }
        return audience.send("POST", formPath(bookingId), Map.of("ticketIds", chosen, "sessionId", sessionId), expectedStatus);
    }

    private static JsonNode requestChange(Browser audience, long holdId, JsonNode preview, int expectedStatus) throws Exception {
        return audience.send("POST", changePath(holdId), Map.of("agreedConsents", List.of("CANCELLATION_POLICY"), "expectedRefundAmount",
                preview.get("refundAmount").asLong(), "expectedPaymentAmount", preview.get("paymentAmount").asLong()), expectedStatus);
    }

    private static void approve(Browser audience, Map<String, Object> approval) throws Exception {
        audience.send("POST", APPROVAL, approval, 200);
    }

    private List<PaymentCancelRequest> refundRequests(int count) {
        ArgumentCaptor<PaymentCancelRequest> requests = ArgumentCaptor.forClass(PaymentCancelRequest.class);
        verify(paymentGatewayPort, times(count)).cancel(requests.capture());
        return requests.getAllValues();
    }

    private long changeRow(long holdId) {
        return jdbcTemplate.queryForObject("SELECT id FROM booking WHERE seat_hold_id = ?", Long.class, holdId);
    }

    private String numberOf(long holdId) {
        return jdbcTemplate.queryForObject("SELECT booking_number FROM booking WHERE seat_hold_id = ? AND status = 'PAID'", String.class, holdId);
    }

    private long tickets(String condition) {
        return count("SELECT count(*) FROM ticket WHERE event_id = ? AND " + condition);
    }

    private long soldSeats() {
        return count("SELECT count(*) FROM seat_stock WHERE event_id = ? AND status = 'SOLD'");
    }

    private int soldStanding() {
        return jdbcTemplate.queryForObject("SELECT sold_count FROM quantity_zone_stock WHERE session_id = ? AND zone_id = ?", Integer.class,
                sunday, standing);
    }

    private static String formPath(long bookingId) {
        return "/api/audience/bookings/" + bookingId + "/change";
    }

    private static String changePath(long holdId) {
        return "/api/audience/seat-holds/" + holdId + "/change";
    }
}
