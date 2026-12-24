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

/** 입장한 티켓이 관객의 화면에 입장 완료로 보이는지(#92). Docker가 없는 환경에서는 건너뛴다. */
@DisplayName("관객 화면의 입장 완료 (진짜 PostgreSQL · 실제 서버)")
class EnteredTicketIntegrationTest extends CheckinTestSupport {

    @Container
    @ServiceConnection
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    @Test
    @DisplayName("두 장 가운데 한 장만 찍으면 내 티켓과 QR 화면, 공유 링크에서 그 티켓만 입장 완료다")
    void onlyScannedTicket() throws Exception {
        openSales();
        Browser seoyeon = audience();
        List<String> qrs = qrsOf(buy(seoyeon, holdSeats(seoyeon, 2)));
        enter(qrs.getFirst());

        List<JsonNode> tickets = ticketsOf(seoyeon);
        assertThat(tickets).extracting(ticket -> ticket.get("status").asString()).containsExactly("ENTERED", "VALID");
        assertThat(tickets.getFirst().get("statusLabel").asString()).isEqualTo("입장 완료");
        assertThat(tickets.getFirst().get("showsQr").asBoolean()).isTrue();

        JsonNode opened = seoyeon.send("GET", "/api/audience/tickets/" + tickets.getFirst().get("ticketId").asLong(), null, 200);
        assertThat(opened.get("tickets").valueStream()).extracting(ticket -> enteredDays(ticket.get("face"))).containsExactly(List.of(true),
                List.of(false));
        assertThat(sharedDays(qrs.get(0))).containsExactly(true);
        assertThat(sharedDays(qrs.get(1))).containsExactly(false);
    }

    @Test
    @DisplayName("2일권은 첫날 들어가면 첫날만 입장한 것으로 보인다")
    void onlyFirstDay() throws Exception {
        List<Long> dates = jdbcTemplate.queryForList("SELECT id FROM event_date WHERE event_id = ? ORDER BY id", Long.class, eventId);
        junghoon.send("POST", eventPath + "/bundle-products",
                Map.of("name", "2일권", "dateIds", dates, "zoneIds", List.of(standing), "discountRate", 10), 201);
        Long bundle = jdbcTemplate.queryForObject("SELECT id FROM bundle_product WHERE event_id = ?", Long.class, eventId);
        openSales();
        Browser seoyeon = audience();
        long hold = seoyeon.send("POST", holdsPath(), Map.of("sessionIds", List.of(saturday, sunday), "bundleProductId", bundle), 200)
                .get("holdId").asLong();
        chooseStanding(seoyeon, hold, 1, 200);
        String qr = qrsOf(buy(seoyeon, hold)).getFirst();
        enter(qr);

        assertThat(enteredDays(ticketsOf(seoyeon).getFirst())).containsExactly(true, false);
        assertThat(sharedDays(qr)).containsExactly(true, false);
    }

    @Test
    @DisplayName("초대권의 티켓을 찍으면 받는 사람의 링크와 주최자의 목록에서 그 티켓만 입장 완료다")
    void invitation() throws Exception {
        List<Long> staffSeats = seats.subList(0, 2);
        junghoon.send("PUT", eventPath + "/staff-seats/exclusion", Map.of("seatIds", staffSeats, "excluded", true), 200);
        openSales();
        String link = junghoon.send("POST", eventPath + "/invitations", Map.of("kind", "GROUP", "sessionIds", List.of(saturday), "delivery",
                "COPY_LINK", "guests", List.of(Map.of("recipient", "○○기업", "seatIds", staffSeats))), 201)
                .get("invitations").get(0).get("link").asString();
        String page = "/api/public/invitations/" + link.substring(link.lastIndexOf('/') + 1);
        enter(new Browser().send("GET", page, null, 200).get("invitation").get("tickets").get(0).get("qrKey").asString());

        JsonNode opened = new Browser().send("GET", page, null, 200).get("invitation").get("tickets");
        assertThat(opened).extracting(ticket -> ticket.get("status").asString()).containsExactly("ENTERED", "VALID");
        assertThat(opened.get(0).get("enteredSessionIds").valueStream().map(JsonNode::asLong)).containsExactly(saturday);
        assertThat(opened.get(0).get("qrKey").isNull()).isFalse();
        assertThat(junghoon.send("GET", eventPath + "/invitations", null, 200).get("invitations").get(0).get("tickets"))
                .extracting(ticket -> ticket.get("status").asString()).containsExactly("ENTERED", "VALID");
    }

    private void enter(String qr) throws Exception {
        CLOCK.moveTo(SATURDAY_DOORS);
        assertThat(scan(tablet(issueAccount(), mainGate), qr, false).get("result").asString()).isEqualTo("ADMITTED");
    }

    private static List<JsonNode> ticketsOf(Browser audience) throws Exception {
        return audience.send("GET", "/api/audience/bookings", null, 200).get("upcoming").get(0).get("bookings").get(0).get("tickets")
                .valueStream().toList();
    }

    private List<Boolean> sharedDays(String qr) throws Exception {
        return enteredDays(new Browser().send("GET", "/api/public/shared-tickets/" + qr, null, 200).get("face"));
    }

    private static List<Boolean> enteredDays(JsonNode ticket) {
        return ticket.get("sessions").valueStream().map(session -> session.get("entered").asBoolean()).toList();
    }
}
