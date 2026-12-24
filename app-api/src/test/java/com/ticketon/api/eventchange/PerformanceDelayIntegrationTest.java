package com.ticketon.api.eventchange;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;

import com.ticketon.domain.payment.PaymentCancelRequest;
import com.ticketon.domain.pricing.Money;
import java.time.LocalDate;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;

/** 공연 지연 환급을 화면부터 환불 · 알림까지 돌린다(#102). 토요일 회차는 19:00~21:00이다. Docker가 없는 환경에서는 건너뛴다. */
@DisplayName("공연 지연 처리 (진짜 PostgreSQL · 실제 서버)")
class PerformanceDelayIntegrationTest extends EventChangeTestSupport {

    @Container
    @ServiceConnection
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    @Test
    @DisplayName("45분 늦으면 입장한 두 장과 2일권의 그날 몫만 10%를 돌려준다. 티켓은 유효하고, 두 번째 처리는 거절한다")
    void delayed() throws Exception {
        long bundle = sellBundle();
        openSales();
        Browser seoyeon = audience();
        Browser dohyun = audience();
        long seats = buySeats(seoyeon, 3);
        long bundled = buyBundle(dohyun, bundle, 1);
        assertThat(codeOf(junghoon.send("GET", path(), null, 409))).isEqualTo("SESSION_NOT_STARTED");
        String day = LocalDate.now().minusDays(3).toString();
        moveTo(saturday, day);
        assertThat(codeOf(junghoon.send("POST", path(), startedAt(day + "T19:45:00+09:00"), 409))).isEqualTo("NO_ENTERED_TICKET");
        enter(seats, saturday, 2);
        enter(bundled, saturday, 1);
        gatewayRefunds();

        JsonNode preview = junghoon.send("GET", path(), null, 200);
        assertThat(preview.get("refundableFrom").asString()).isEqualTo(day + "T19:30:00+09:00");
        assertThat(preview.get("tickets").asInt()).isEqualTo(3);
        assertThat(preview.get("absentTickets").asInt()).isEqualTo(1);
        assertThat(preview.get("refundLines").valueStream().map(JsonNode::toString)).containsExactly(
                "{\"zoneName\":\"R석\",\"count\":2,\"unitAmount\":5000,\"total\":10000}",
                "{\"zoneName\":\"스탠딩\",\"count\":1,\"unitAmount\":2700,\"total\":2700}");
        assertThat(preview.get("refundAmount").asLong()).isEqualTo(12_700);
        assertThat(codeOf(junghoon.send("POST", path(), startedAt(day + "T19:10:00+09:00"), 409))).isEqualTo("DELAY_TOO_SHORT");

        JsonNode result = junghoon.send("POST", path(), startedAt(day + "T19:45:00+09:00"), 200);

        assertThat(result.get("tickets").asInt()).isEqualTo(3);
        assertThat(result.get("refundAmount").asLong()).isEqualTo(12_700);
        assertThat(linesOf(history(seoyeon, seats))).containsExactly("PAYMENT 150000", "DELAY_REFUND 10000");
        assertThat(linesOf(history(dohyun, bundled))).containsExactly("PAYMENT 54000", "DELAY_REFUND 2700");
        assertThat(count("SELECT count(*) FROM ticket WHERE event_id = ? AND cancelled_at IS NULL")).isEqualTo(4);
        ArgumentCaptor<PaymentCancelRequest> refunds = ArgumentCaptor.forClass(PaymentCancelRequest.class);
        verify(paymentGatewayPort, timeout(10_000).times(2)).cancel(refunds.capture());
        assertThat(refunds.getAllValues()).extracting(PaymentCancelRequest::amount)
                .containsExactlyInAnyOrder(Money.of(10_000), Money.of(2_700));
        awaitNotices("DELAY_REFUNDED", 2);
        assertThat(notices("DELAY_REFUNDED")).allMatch(body -> body.contains("45분 늦게 시작해") && body.contains("티켓은 그대로 유효합니다"));
        assertThat(operations().getFirst()).startsWith("공연 지연 처리: ").endsWith("(45분, 3장 환급)");
        assertThat(codeOf(junghoon.send("POST", path(), startedAt(day + "T19:45:00+09:00"), 409))).isEqualTo("DELAY_ALREADY_HANDLED");
        assertThat(junghoon.send("GET", sessionPath(saturday, "interruption"), null, 200).get("refundableUntil").asString())
                .as("중단은 실제 시작부터 센다").isEqualTo(day + "T20:45:00+09:00");
    }

    @Test
    @DisplayName("행사가 끝나고 31일이 지났거나, 정산이 끝났거나, 소유자가 아니면 처리하지 않는다")
    void refused() throws Exception {
        openSales();
        long seats = buySeats(audience(), 1);
        moveTo(saturday, LocalDate.now().minusDays(33).toString());
        moveTo(sunday, LocalDate.now().minusDays(32).toString());
        enter(seats, saturday, 1);
        assertThat(codeOf(junghoon.send("GET", path(), null, 409))).isEqualTo("DELAY_HANDLING_CLOSED");

        moveTo(sunday, LocalDate.now().minusDays(2).toString());
        junghoon.send("GET", path(), null, 200);
        jdbcTemplate.update("UPDATE event SET status = 'SETTLED' WHERE id = ?", eventId);
        assertThat(codeOf(junghoon.send("GET", path(), null, 409))).isEqualTo("EVENT_ALREADY_SETTLED");
        handOverOwnership();
        assertThat(codeOf(junghoon.send("GET", path(), null, 403))).isEqualTo("OWNER_ONLY_ACTION");
        verify(paymentGatewayPort, never()).cancel(any());
    }

    private String path() {
        return sessionPath(saturday, "delay");
    }

    private static Map<String, Object> startedAt(String time) {
        return Map.of("actualStart", time);
    }
}
