package com.ticketon.api.checkin;

import static org.assertj.core.api.Assertions.assertThat;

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

    private void enter(String qr) throws Exception {
        CLOCK.moveTo(SATURDAY_DOORS);
        assertThat(scan(tablet(issueAccount(), mainGate), qr, false).get("result").asString()).isEqualTo("ADMITTED");
    }
}
