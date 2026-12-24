package com.ticketon.api.booking;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;

/** 산 사람의 QR 보기와 로그인 없는 공유 링크(#77 완료 조건). Docker가 없는 환경에서는 건너뛴다. */
@DisplayName("QR 보기와 공유 링크 (진짜 PostgreSQL · 실제 서버)")
class TicketQrIntegrationTest extends BoughtTicketsTestSupport {

    private static final String TICKETS = "/api/audience/tickets/";

    @Container
    @ServiceConnection
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    @Test
    @DisplayName("산 사람은 QR을 열고 같은 예매 건의 유효한 티켓을 순번대로 넘겨 본다. 취소된 티켓은 빠진다")
    void ownTicket() throws Exception {
        openSales();
        Browser seoyeon = audience();
        List<Long> tickets = ticketsOf(buy(seoyeon, holdSeats(seoyeon, 3)));
        cancel(tickets.get(1));

        JsonNode opened = seoyeon.send("GET", TICKETS + tickets.get(0), null, 200);

        assertThat(opened.get("tickets").valueStream().map(ticket -> ticket.get("ticketId").asLong())).containsExactly(tickets.get(0), tickets.get(2));
        JsonNode first = opened.get("tickets").get(0);
        assertThat(first.get("qrKey").asString()).isEqualTo(qrKeyOf(tickets.get(0)));
        assertThat(first.get("face").get("place").asString()).isEqualTo("1열 1번");
        assertThat(first.get("face").get("zoneName").asString()).isEqualTo("R석");
        assertThat(opened.get("transferNotice").asString()).startsWith("티켓 양도 기능은 제공하지 않습니다.");
        assertThat(seoyeon.send("GET", TICKETS + tickets.get(1), null, 409).get("code").asString()).isEqualTo("TICKET_QR_CANCELLED");
        endSaturday();
        assertThat(seoyeon.send("GET", TICKETS + tickets.get(0), null, 409).get("code").asString()).isEqualTo("TICKET_QR_ENDED");
    }

    @Test
    @DisplayName("남의 티켓은 403이고, 로그인하지 않으면 401이다")
    void othersTicket() throws Exception {
        openSales();
        Browser seoyeon = audience();
        long ticket = ticketsOf(buy(seoyeon, holdSeats(seoyeon, 1))).getFirst();

        assertThat(audience().send("GET", TICKETS + ticket, null, 403).get("code").asString()).isEqualTo("TICKET_NOT_OWNED");
        new Browser().send("GET", TICKETS + ticket, null, 401);
        assertThat(seoyeon.send("GET", TICKETS + 999_999_999, null, 404).get("code").asString()).isEqualTo("TICKET_NOT_FOUND");
    }

    @Test
    @DisplayName("공유 링크는 로그인 없이 열리고, 수량형은 자리 대신 티켓 번호가 보인다")
    void sharedTicket() throws Exception {
        openSales();
        Browser seoyeon = audience();
        long hold = start(seoyeon, saturday).get("holdId").asLong();
        chooseStanding(seoyeon, hold, 1, 200);
        long ticket = ticketsOf(buy(seoyeon, hold)).getFirst();

        JsonNode shared = share(qrKeyOf(ticket), 200);

        assertThat(shared.get("invalid").isNull()).isTrue();
        assertThat(shared.get("face").get("place").asString()).matches("[0-9]{4}-1");
        assertThat(shared.get("face").get("zoneName").asString()).isEqualTo("스탠딩");
        assertThat(shared.get("face").get("sessions").get(0).get("date").asString()).isEqualTo("2027-05-08");
    }

    @Test
    @DisplayName("무효가 된 링크는 까닭을 가른다 — 재발행, 행사 종료, 취소. 겹치면 취소, 종료, 재발행 차례다")
    void invalidLinks() throws Exception {
        openSales();
        Browser seoyeon = audience();
        long ticket = ticketsOf(buy(seoyeon, holdSeats(seoyeon, 1))).getFirst();
        String oldKey = qrKeyOf(ticket);
        String newKey = new StringBuilder(oldKey).reverse().toString();
        jdbcTemplate.update("INSERT INTO ticket_previous_qr_key (qr_key, ticket_id, replaced_at) VALUES (?, ?, now())", oldKey, ticket);
        jdbcTemplate.update("UPDATE ticket SET qr_key = ? WHERE id = ?", newKey, ticket);

        assertInvalid(oldKey, "REISSUED", "재발행으로 바뀐 티켓입니다", "예매하신 분께 새 링크를 받아 주세요.");
        assertThat(share(newKey, 200).get("face").get("place").asString()).isEqualTo("1열 1번");

        endSaturday();
        assertInvalid(newKey, "EVENT_ENDED", "종료된 행사입니다", null);
        assertInvalid(oldKey, "EVENT_ENDED", "종료된 행사입니다", null);

        cancel(ticket);
        assertInvalid(oldKey, "CANCELLED", "취소된 티켓입니다", "예매하신 분께 확인해 주세요.");
    }

    @Test
    @DisplayName("아무 티켓도 가리키지 않는 링크는 404다")
    void unknownLink() throws Exception {
        for (String key : List.of("short", "a".repeat(32))) {
            assertThat(share(key, 404).get("code").asString()).isEqualTo("TICKET_NOT_FOUND");
        }
    }

    private void assertInvalid(String qrKey, String reason, String title, String guidance) throws Exception {
        JsonNode shared = share(qrKey, 200);
        assertThat(shared.get("face").isNull()).isTrue();
        JsonNode invalid = shared.get("invalid");
        assertThat(invalid.get("reason").asString()).isEqualTo(reason);
        assertThat(invalid.get("title").asString()).isEqualTo(title);
        assertThat(invalid.get("guidance").isNull() ? null : invalid.get("guidance").asString()).isEqualTo(guidance);
    }

    /** 로그인하지 않은 브라우저로 연다. */
    private JsonNode share(String qrKey, int expectedStatus) throws Exception {
        return new Browser().send("GET", "/api/public/shared-tickets/" + qrKey, null, expectedStatus);
    }

    private List<Long> ticketsOf(long bookingId) {
        return jdbcTemplate.queryForList("SELECT id FROM ticket WHERE parent_kind = 'BOOKING' AND parent_id = ? ORDER BY sequence", Long.class,
                bookingId);
    }

    private String qrKeyOf(long ticketId) {
        return jdbcTemplate.queryForObject("SELECT qr_key FROM ticket WHERE id = ?", String.class, ticketId);
    }

    /** 취소 기능은 아직 없어 티켓만 취소로 둔다. */
    private void cancel(long ticketId) {
        jdbcTemplate.update("UPDATE ticket SET cancelled_at = now(), cancellation_reason = 'AUDIENCE_CANCELLATION' WHERE id = ?", ticketId);
    }

    private void endSaturday() {
        jdbcTemplate.update("UPDATE event_date SET calendar_date = '2026-05-08' WHERE id = (SELECT date_id FROM event_session WHERE id = ?)",
                saturday);
    }
}
