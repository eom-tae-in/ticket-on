package com.ticketon.api.booking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.ticketon.application.event.port.out.PerformerChangeRepository;
import com.ticketon.domain.event.PerformerChange;
import com.ticketon.domain.payment.GatewayPayment;
import com.ticketon.domain.payment.GatewayPaymentStatus;
import com.ticketon.domain.payment.PaymentCancelRequest;
import com.ticketon.domain.payment.PaymentGatewayResult;
import com.ticketon.domain.pricing.Money;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;

/** 출연자가 바뀐 날의 포기를 화면부터 환불까지 돌린다(#104 완료 조건). 2일권 54,000원, 날마다 30,000원이다. Docker가 없는 환경에서는 건너뛴다. */
@DisplayName("묶음권 하루 포기 (진짜 PostgreSQL · 실제 서버)")
class BundleDayForfeitIntegrationTest extends BoughtTicketsTestSupport {

    @Container
    @ServiceConnection
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    @Autowired
    private PerformerChangeRepository performerChangeRepository;

    @Test
    @DisplayName("바뀐 날의 몫과 배상만 나가고, 그날 자리만 다시 팔리고, 이후 취소는 남은 돈으로 계산한다")
    void changedDay() throws Exception {
        Browser dohyun = audience();
        long booking = buyBundle(dohyun);
        long ticket = ticketOf(dohyun).get("ticketId").asLong();
        assertThat(ticketOf(dohyun).get("forfeitableDates")).isEmpty();
        assertThat(form(dohyun, ticket, 200).get("days")).isEmpty();
        announce(saturday);
        gatewayRefunds();

        assertThat(ticketOf(dohyun).get("forfeitableDates").get(0).asString()).isEqualTo("2027-05-08");
        JsonNode form = form(dohyun, ticket, 200);
        assertThat(form.get("bundleName").asString()).isEqualTo("2일권");
        assertThat(form.get("paidAmount").asLong()).isEqualTo(54_000);
        JsonNode day = form.get("days").get(0);
        assertThat(form.get("days")).hasSize(1);
        assertThat(day.get("changes").get(0).asString()).isEqualTo("밴드 파도 → 밴드 물결");
        assertThat(day.get("dayPrice").asLong()).isEqualTo(30_000);
        assertThat(day.get("dayPriceTotal").asLong()).isEqualTo(60_000);
        assertThat(day.get("refundAmount").asLong()).isEqualTo(27_000);
        assertThat(day.get("compensation").asLong()).isEqualTo(2_700);

        forfeit(dohyun, ticket, saturday, 204);

        ArgumentCaptor<PaymentCancelRequest> refund = ArgumentCaptor.forClass(PaymentCancelRequest.class);
        verify(paymentGatewayPort).cancel(refund.capture());
        assertThat(refund.getValue().amount()).isEqualTo(Money.of(27_000));
        assertThat(sold(saturday)).isZero();
        assertThat(sold(sunday)).isEqualTo(1);
        JsonNode line = ticketOf(dohyun);
        assertThat(line.get("status").asString()).isEqualTo("VALID");
        assertThat(line.get("showsQr").asBoolean()).isTrue();
        assertThat(line.get("sessions").get(0).get("forfeited").asBoolean()).isTrue();
        assertThat(line.get("sessions").get(1).get("forfeited").asBoolean()).isFalse();
        assertThat(line.get("forfeitedDays").get(0).get("refundAmount").asLong()).isEqualTo(27_000);
        assertThat(line.get("forfeitedDays").get(0).get("compensation").asLong()).isEqualTo(2_700);
        assertThat(line.get("forfeitableDates")).isEmpty();
        JsonNode history = dohyun.send("GET", "/api/audience/bookings/" + booking + "/payment-history", null, 200);
        assertThat(history.get("entries").valueStream().map(entry -> entry.get("kind").asString()))
                .containsExactlyInAnyOrder("PAYMENT", "REFUND", "COMPENSATION");
        assertThat(history.get("netPaidAmount").asLong()).isEqualTo(27_000);

        JsonNode cancellation = dohyun.send("GET", "/api/audience/events/" + publicAddress + "/cancellation", null, 200);
        JsonNode remaining = cancellation.get("bookings").get(0).get("choices").get(0).get("tickets").get(0);
        assertThat(remaining.get("refundAmount").asLong()).isEqualTo(27_000);
        assertThat(remaining.get("viewingDate").asString()).isEqualTo("2027-05-09");
    }

    @Test
    @DisplayName("바뀌지 않은 날, 남의 티켓, 시작한 날은 포기하지 못한다")
    void refused() throws Exception {
        Browser dohyun = audience();
        buyBundle(dohyun);
        long ticket = ticketOf(dohyun).get("ticketId").asLong();
        announce(saturday);

        assertThat(forfeit(dohyun, ticket, sunday, 409).get("code").asString()).isEqualTo("FORFEIT_NOT_AVAILABLE");
        Browser friend = audience();
        assertThat(form(friend, ticket, 403).get("code").asString()).isEqualTo("TICKET_NOT_OWNED");
        assertThat(forfeit(friend, ticket, saturday, 403).get("code").asString()).isEqualTo("TICKET_NOT_OWNED");
        jdbcTemplate.update("UPDATE event_date SET calendar_date = '2026-05-08' WHERE id = (SELECT date_id FROM event_session WHERE id = ?)",
                saturday);
        assertThat(forfeit(dohyun, ticket, saturday, 409).get("code").asString()).isEqualTo("FORFEIT_CLOSED");

        verify(paymentGatewayPort, never()).cancel(any());
    }

    @Test
    @DisplayName("동시에 두 번 눌러도 한 번만 돌려준다")
    void twiceAtOnce() throws Exception {
        Browser dohyun = audience();
        buyBundle(dohyun);
        long ticket = ticketOf(dohyun).get("ticketId").asLong();
        announce(saturday);
        gatewayRefunds();
        Map<String, Object> body = Map.of("sessionId", saturday);

        List<HttpResponse<String>> answers = atOnce(() -> dohyun.exchange("POST", path(ticket), body),
                () -> dohyun.exchange("POST", path(ticket), body));

        assertThat(answers).extracting(HttpResponse::statusCode).containsExactlyInAnyOrder(204, 409);
        verify(paymentGatewayPort).cancel(any());
    }

    private long buyBundle(Browser audience) throws Exception {
        List<Long> dates = jdbcTemplate.queryForList("SELECT id FROM event_date WHERE event_id = ? ORDER BY calendar_date", Long.class, eventId);
        junghoon.send("POST", eventPath + "/bundle-products", Map.of("name", "2일권", "dateIds", dates, "zoneIds", List.of(standing),
                "discountRate", 10), 201);
        long bundle = count("SELECT id FROM bundle_product WHERE event_id = ?");
        openSales();
        long hold = audience.send("POST", holdsPath(), Map.of("sessionIds", List.of(saturday, sunday), "bundleProductId", bundle), 200)
                .get("holdId").asLong();
        chooseStanding(audience, hold, 1, 200);
        return buy(audience, hold);
    }

    private void announce(long sessionId) {
        performerChangeRepository.add(eventId, new PerformerChange(sessionId, "밴드 파도 → 밴드 물결", Instant.now()));
    }

    private void gatewayRefunds() {
        given(paymentGatewayPort.cancel(any())).willAnswer(call -> {
            PaymentCancelRequest request = call.getArgument(0);
            return new PaymentGatewayResult.Success(new GatewayPayment(request.paymentKey(), "주문", GatewayPaymentStatus.PARTIALLY_CANCELLED,
                    request.amount(), Money.ZERO));
        });
    }

    private Integer sold(long sessionId) {
        return jdbcTemplate.queryForObject("SELECT sold_count FROM quantity_zone_stock WHERE session_id = ? AND zone_id = ?", Integer.class,
                sessionId, standing);
    }

    private static JsonNode ticketOf(Browser audience) throws Exception {
        return audience.send("GET", "/api/audience/bookings", null, 200).get("upcoming").get(0).get("bookings").get(0).get("tickets").get(0);
    }

    private static JsonNode form(Browser audience, long ticketId, int expectedStatus) throws Exception {
        return audience.send("GET", path(ticketId), null, expectedStatus);
    }

    private static JsonNode forfeit(Browser audience, long ticketId, long sessionId, int expectedStatus) throws Exception {
        return audience.send("POST", path(ticketId), Map.of("sessionId", sessionId), expectedStatus);
    }

    private static String path(long ticketId) {
        return "/api/audience/tickets/" + ticketId + "/day-forfeit";
    }
}
