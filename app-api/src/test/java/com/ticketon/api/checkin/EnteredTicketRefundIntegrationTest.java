package com.ticketon.api.checkin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;

import com.ticketon.domain.payment.GatewayPayment;
import com.ticketon.domain.payment.GatewayPaymentStatus;
import com.ticketon.domain.payment.PaymentCancelRequest;
import com.ticketon.domain.payment.PaymentGatewayResult;
import com.ticketon.domain.pricing.Money;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;

/** 이미 입장한 티켓을 돌려받거나 바꾸려 할 때(docs/08 "취소 마감"). Docker가 없는 환경에서는 건너뛴다. */
@DisplayName("입장한 티켓의 환불 (진짜 PostgreSQL · 실제 서버)")
class EnteredTicketRefundIntegrationTest extends CheckinTestSupport {

    @Container
    @ServiceConnection
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    @Test
    @DisplayName("입장한 티켓은 공연이 시작하기 전이라도 취소할 수 없고, 함께 산 티켓은 취소할 수 있다")
    void cancellation() throws Exception {
        openSales();
        Browser seoyeon = audience();
        enter(qrsOf(buy(seoyeon, holdSeats(seoyeon, 2))).getFirst());
        String path = "/api/audience/events/" + publicAddress + "/cancellation";

        JsonNode choices = seoyeon.send("GET", path, null, 200).get("bookings").get(0).get("choices");

        assertThat(choices.get(0).get("tickets")).isEmpty();
        assertThat(choices.get(0).get("refusalMessage").asString()).isEqualTo("이미 입장한 티켓은 취소할 수 없습니다.");
        assertThat(choices.get(1).get("tickets")).hasSize(1);
        Map<String, Object> body = Map.of("choices", List.of(Map.of("ticketId", choices.get(0).get("ticketId").asLong(), "count", 1)),
                "expectedReturnAmount", 0);
        assertThat(seoyeon.send("POST", path, body, 409).get("code").asString()).isEqualTo("CANCELLATION_AFTER_ENTRY");
    }

    @Test
    @DisplayName("입장한 티켓은 변경할 수 없고, 함께 산 티켓은 바꿀 수 있다")
    void change() throws Exception {
        openSales();
        bookableUntilStart();
        Browser seoyeon = audience();
        long booking = buy(seoyeon, holdSeats(seoyeon, 2));
        enter(qrsOf(booking).getFirst());
        String path = "/api/audience/bookings/" + booking + "/change";

        JsonNode tickets = seoyeon.send("GET", path, null, 200).get("tickets");

        assertThat(tickets.get(0).get("refusalMessage").asString()).isEqualTo("이미 입장한 티켓은 변경할 수 없습니다.");
        assertThat(tickets.get(1).get("refusalMessage").isNull()).isTrue();
        assertThat(seoyeon.send("POST", path, Map.of("ticketIds", List.of(tickets.get(0).get("ticketId").asLong()), "sessionId", sunday), 409)
                .get("code").asString()).isEqualTo("CHANGE_AFTER_ENTRY");
    }

    @Test
    @DisplayName("새 자리를 결제하는 사이 기존 티켓으로 입장했으면 새 결제만 전액 환불하고 기존 티켓은 그대로다")
    void enteredWhilePaying() throws Exception {
        openSales();
        bookableUntilStart();
        Browser seoyeon = audience();
        long booking = buy(seoyeon, holdSeats(seoyeon, 1));
        long ticket = count("SELECT id FROM ticket WHERE event_id = ?");
        CLOCK.moveTo(SATURDAY_DOORS);
        long hold = seoyeon.send("POST", "/api/audience/bookings/" + booking + "/change", Map.of("ticketIds", List.of(ticket), "sessionId", sunday),
                200).get("holdId").asLong();
        chooseStanding(seoyeon, hold, 1, 200);
        String change = "/api/audience/seat-holds/" + hold + "/change";
        JsonNode preview = seoyeon.send("GET", change, null, 200);
        JsonNode payment = seoyeon.send("POST", change, Map.of("agreedConsents", List.of("CANCELLATION_POLICY"), "expectedRefundAmount",
                preview.get("refundAmount").asLong(), "expectedPaymentAmount", preview.get("paymentAmount").asLong()), 201);
        given(paymentGatewayPort.cancel(any())).willAnswer(call -> {
            PaymentCancelRequest request = call.getArgument(0);
            return new PaymentGatewayResult.Success(new GatewayPayment(request.paymentKey(), "주문", GatewayPaymentStatus.CANCELLED,
                    request.amount(), Money.ZERO));
        });
        enter(qrsOf(booking).getFirst());

        assertThat(approve(seoyeon, payment, 200).get("refundedForError").asBoolean()).isTrue();
        assertThat(count("SELECT count(*) FROM ticket WHERE event_id = ? AND cancelled_at IS NULL")).isEqualTo(1);
    }

    /** 검표가 열린 뒤에도 예매와 변경을 받는 행사로 만든다. */
    private void bookableUntilStart() {
        jdbcTemplate.update("UPDATE event SET booking_close_lead_minutes = 0 WHERE id = ?", eventId);
    }

    private void enter(String qr) throws Exception {
        CLOCK.moveTo(SATURDAY_DOORS);
        assertThat(scan(tablet(issueAccount(), mainGate), qr, false).get("result").asString()).isEqualTo("ADMITTED");
    }
}
