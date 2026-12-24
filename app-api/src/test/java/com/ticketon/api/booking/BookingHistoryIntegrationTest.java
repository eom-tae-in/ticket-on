package com.ticketon.api.booking;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;

/** 산 표가 예매 내역과 결제 · 환불 내역에 어떻게 보이는지(#76 완료 조건). Docker가 없는 환경에서는 건너뛴다. */
@DisplayName("예매 내역 (진짜 PostgreSQL · 실제 서버)")
class BookingHistoryIntegrationTest extends BoughtTicketsTestSupport {

    private static final String BOOKINGS = "/api/audience/bookings";

    @Container
    @ServiceConnection
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    @Test
    @DisplayName("같은 행사의 예매 두 건은 카드 하나에 최근 예매부터 담기고, 총 장수는 유효한 티켓만 센다")
    void oneCardPerEvent() throws Exception {
        openSales();
        Browser seoyeon = audience();
        long first = buy(seoyeon, holdSeats(seoyeon, 2));
        long hold = start(seoyeon, sunday).get("holdId").asLong();
        chooseStanding(seoyeon, hold, 1, 200);
        long second = buy(seoyeon, hold);
        cancelFirstTicket(first, "AUDIENCE_CANCELLATION");

        JsonNode history = seoyeon.send("GET", BOOKINGS, null, 200);

        assertThat(history.get("past")).isEmpty();
        assertThat(history.get("upcoming")).hasSize(1);
        JsonNode card = history.get("upcoming").get(0);
        assertThat(card.get("eventTitle").asString()).isEqualTo("새벽의 끝");
        assertThat(card.get("validTicketCount").asInt()).isEqualTo(2);
        assertThat(card.get("sessions").valueStream().map(session -> session.get("date").asString() + " " + session.get("startTime").asString()))
                .containsExactly("2027-05-08 19:00", "2027-05-09 19:00");
        assertThat(card.get("bookings").valueStream().map(booking -> booking.get("bookingId").asLong())).containsExactly(second, first);
        assertThat(card.get("bookings").get(0).get("bookedAt").asString()).endsWith("+09:00");
        JsonNode standingTicket = card.get("bookings").get(0).get("tickets").get(0);
        assertThat(standingTicket.get("label").asString()).isEqualTo("스탠딩 · " + standingTicket.get("number").asString());

        JsonNode tickets = card.get("bookings").get(1).get("tickets");
        assertThat(tickets.valueStream().map(ticket -> ticket.get("label").asString())).containsExactly("R석 1열 2번", "R석 1열 1번");
        assertThat(tickets.get(0).get("showsQr").asBoolean()).isTrue();
        assertThat(tickets.get(1).get("showsQr").asBoolean()).isFalse();
        assertThat(tickets.get(1).get("status").asString()).isEqualTo("CANCELLED");
        assertThat(tickets.get(1).get("statusLabel").asString()).isEqualTo("취소됨 · 관객 취소");
    }

    @Test
    @DisplayName("구역 이름을 고치면 산 티켓의 표기도 따라 바뀌고, 회차가 끝나거나 전부 취소되면 지난 예매로 내려간다")
    void past() throws Exception {
        openSales();
        Browser seoyeon = audience();
        long booking = buy(seoyeon, holdSeats(seoyeon, 1));
        Browser other = audience();
        cancelFirstTicket(buy(other, start(other, saturday, seats.getLast())), "SESSION_CANCELLED");

        JsonNode cancelled = other.send("GET", BOOKINGS, null, 200);
        assertThat(cancelled.get("upcoming")).isEmpty();
        assertThat(cancelled.get("past").get(0).get("validTicketCount").asInt()).isZero();
        assertThat(cancelled.get("past").get(0).get("sessions")).hasSize(1);

        jdbcTemplate.update("UPDATE event_zone SET name = 'VIP석' WHERE id = ?", reserved);
        jdbcTemplate.update("UPDATE event_date SET calendar_date = '2026-05-08' WHERE id = (SELECT date_id FROM event_session WHERE id = ?)",
                saturday);
        JsonNode ended = seoyeon.send("GET", BOOKINGS, null, 200);
        assertThat(ended.get("upcoming")).isEmpty();
        JsonNode line = ended.get("past").get(0).get("bookings").get(0);
        assertThat(line.get("bookingId").asLong()).isEqualTo(booking);
        assertThat(line.get("tickets").get(0).get("statusLabel").asString()).isEqualTo("공연 종료");
        assertThat(line.get("tickets").get(0).get("label").asString()).isEqualTo("VIP석 1열 1번");
        assertThat(line.get("tickets").get(0).get("showsQr").asBoolean()).isFalse();
    }

    @Test
    @DisplayName("결제를 마치지 않은 예매 건, 남의 예매 건, 초대권은 보이지 않는다")
    void onlyOwnPaidBookings() throws Exception {
        openSales();
        Browser seoyeon = audience();
        requestPayment(seoyeon, holdSeats(seoyeon, 1), null, 201);
        Browser other = audience();
        long othersBooking = buy(other, start(other, saturday, seats.getLast()));

        jdbcTemplate.update("""
                INSERT INTO ticket (event_id, parent_kind, parent_id, parent_number, sequence, zone_id, partially_refunded_amount,
                    exempt_postponement, exempt_venue_change, exempt_session_time_change, exempt_performer_change, compensated_on_cancel, qr_key)
                SELECT event_id, 'INVITATION', parent_id, parent_number, sequence, zone_id, 0, false, false, false, false, false, reverse(qr_key)
                FROM ticket WHERE parent_kind = 'BOOKING' AND parent_id = ?""", othersBooking);

        JsonNode history = seoyeon.send("GET", BOOKINGS, null, 200);

        assertThat(other.send("GET", BOOKINGS, null, 200).get("upcoming").get(0).get("validTicketCount").asInt()).isEqualTo(1);
        assertThat(history.get("upcoming")).isEmpty();
        assertThat(history.get("past")).isEmpty();
        for (String path : List.of("", "/payment-history")) {
            assertThat(seoyeon.send("GET", BOOKINGS + "/" + othersBooking + path, null, 404).get("code").asString()).isEqualTo("BOOKING_NOT_FOUND");
        }
    }

    @Test
    @DisplayName("완료 화면과 결제 · 환불 내역에는 자리, 회차, 금액이 나온다")
    void summaryAndPaymentHistory() throws Exception {
        openSales();
        Browser seoyeon = audience();
        long booking = buy(seoyeon, holdSeats(seoyeon, 2));

        JsonNode summary = seoyeon.send("GET", BOOKINGS + "/" + booking, null, 200);
        assertThat(summary.get("ticketLabels").valueStream().map(JsonNode::asString)).containsExactly("R석 1열 1번", "R석 1열 2번");
        assertThat(summary.get("paidAmount").asLong()).isEqualTo(100_000);
        assertThat(summary.get("bookerPhoneNumber").asString()).matches("010-\\*{4}-\\d{4}");
        assertThat(summary.get("refundedForError").asBoolean()).isFalse();

        JsonNode history = seoyeon.send("GET", BOOKINGS + "/" + booking + "/payment-history", null, 200);
        assertThat(history.get("netPaidAmount").asLong()).isEqualTo(100_000);
        assertThat(history.get("discountSummary").asString()).isEqualTo("없음");
        assertThat(history.get("entries")).hasSize(1);
        JsonNode entry = history.get("entries").get(0);
        assertThat(entry.get("label").asString()).isEqualTo("결제");
        assertThat(entry.get("description").asString()).contains("1열 1", "5/8 19:00");
        assertThat(entry.get("returned").asBoolean()).isFalse();
    }

    private long start(Browser audience, long sessionId, long seatId) throws Exception {
        long hold = start(audience, sessionId).get("holdId").asLong();
        audience.send("PUT", seatPath(hold, seatId), null, 200);
        return hold;
    }

    /** 취소 기능은 아직 없어 티켓만 취소로 둔다. */
    private void cancelFirstTicket(long bookingId, String reason) {
        jdbcTemplate.update("UPDATE ticket SET cancelled_at = now(), cancellation_reason = ? WHERE parent_kind = 'BOOKING' AND parent_id = ? "
                + "AND sequence = 1", reason, bookingId);
    }
}
