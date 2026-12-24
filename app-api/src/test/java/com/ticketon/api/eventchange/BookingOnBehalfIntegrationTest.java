package com.ticketon.api.eventchange;

import static org.assertj.core.api.Assertions.assertThat;

import com.ticketon.common.KoreanTime;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;

/** 관리자가 예매를 찾아 오류로 못 한 취소를 대신한다(#126 #127). Docker가 없는 환경에서는 건너뛴다. */
@DisplayName("예매 찾기와 대신 취소 (진짜 PostgreSQL · 실제 서버)")
class BookingOnBehalfIntegrationTest extends EventChangeTestSupport {

    private static final String INQUIRIES = "/api/admin/cancellation-inquiries/";
    private static final String ERROR = "23:50에 취소를 눌렀는데 오류가 났습니다.";

    @Container
    @ServiceConnection
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    @Test
    @DisplayName("3일 전 밤에 문의한 취소를 다음 날 처리해도 문의한 시각의 공제 20%로 환불한다")
    void cancelsAtTheInquiredTime() throws Exception {
        openSales();
        Browser haneul = audience();
        long booking = buySeats(haneul, 2);
        twoDaysBefore(booking);
        gatewayRefunds();
        Browser admin = admin();
        assertThat(selfRefund(haneul)).as("지금 직접 취소하면 2일 전 30%%").isEqualTo(35_000);

        long inquiry = register(admin, booking, yesterdayNight(), 201).get("inquiryId").asLong();

        assertThat(waitingInquiries(admin)).contains(inquiry);
        JsonNode review = admin.send("GET", INQUIRIES + inquiry, null, 200);
        assertThat(review.get("errorDescription").asString()).isEqualTo(ERROR);
        assertThat(review.get("choices")).hasSize(2);
        assertThat(refundOf(review.get("choices").get(0))).isEqualTo(40_000);
        assertThat(codeOf(cancel(admin, inquiry, review.get("choices").get(0), 35_000, 409))).isEqualTo("CANCELLATION_REFUND_CHANGED");

        cancel(admin, inquiry, review.get("choices").get(0), 40_000, 204);

        assertThat(waitingInquiries(admin)).doesNotContain(inquiry);
        assertThat(linesOf(history(haneul, booking)).toString()).contains("40000");
        JsonNode tickets = admin.send("GET", "/api/admin/bookings/" + booking, null, 200).get("tickets");
        assertThat(tickets.valueStream().map(ticket -> ticket.get("cancellationReason").asString(null))).containsExactlyInAnyOrder("관리자 조치", null);
        awaitNotices("CANCELLATION_REFUNDED", 1);
        assertThat(codeOf(cancel(admin, inquiry, review.get("choices").get(1), 40_000, 409))).isEqualTo("CANCELLATION_INQUIRY_ALREADY_CLOSED");
        assertThat(jdbcTemplate.queryForList("SELECT summary FROM admin_operation_record WHERE target_kind = 'BOOKING' AND target_id = ? ORDER BY id",
                String.class, booking)).hasSize(2);
    }

    @Test
    @DisplayName("문의한 시각에는 되던 취소도 회차가 시작했으면 관리자도 못 한다")
    void sessionStarted() throws Exception {
        openSales();
        long booking = buySeats(audience(), 1);
        twoDaysBefore(booking);
        Browser admin = admin();
        long inquiry = register(admin, booking, yesterdayNight(), 201).get("inquiryId").asLong();
        JsonNode choice = admin.send("GET", INQUIRIES + inquiry, null, 200).get("choices").get(0);
        moveTo(saturday, LocalDate.now(KoreanTime.ZONE).minusDays(1).toString());

        assertThat(codeOf(cancel(admin, inquiry, choice, 40_000, 409))).isEqualTo("CANCELLATION_CLOSED");
        assertThat(count("SELECT count(*) FROM seat_stock WHERE event_id = ? AND status = 'SOLD'")).isEqualTo(1);
    }

    @Test
    @DisplayName("오류가 없었으면 반려하고, 한 예매에 기다리는 문의는 하나다")
    void rejects() throws Exception {
        openSales();
        long booking = buySeats(audience(), 1);
        twoDaysBefore(booking);
        Browser admin = admin();
        assertThat(codeOf(register(admin, booking, OffsetDateTime.now(KoreanTime.ZONE).plusHours(1), 409))).isEqualTo("CANCELLATION_INQUIRY_TIME_INVALID");
        long inquiry = register(admin, booking, yesterdayNight(), 201).get("inquiryId").asLong();
        assertThat(codeOf(register(admin, booking, yesterdayNight(), 409))).isEqualTo("CANCELLATION_INQUIRY_ALREADY_WAITING");

        admin.send("POST", INQUIRIES + inquiry + "/rejection", Map.of("reason", "그 시각에 실패한 기록이 없습니다."), 204);

        assertThat(waitingInquiries(admin)).doesNotContain(inquiry);
        JsonNode closed = admin.send("GET", INQUIRIES + inquiry, null, 200);
        assertThat(closed.get("status").asString()).isEqualTo("REJECTED");
        assertThat(closed.get("choices")).isEmpty();
        assertThat(register(admin, booking, yesterdayNight(), 201).get("inquiryId").asLong()).isNotEqualTo(inquiry);
    }

    @Test
    @DisplayName("예매번호 끝 네 자리나 이메일로 찾는다. 주최자는 부르지 못한다")
    void search() throws Exception {
        openSales();
        long booking = buySeats(audience(), 2);
        String number = jdbcTemplate.queryForObject("SELECT booking_number FROM booking WHERE id = ?", String.class, booking);
        String email = jdbcTemplate.queryForObject("""
                SELECT audience_account.email FROM audience_account JOIN booking ON booking.audience_account_id = audience_account.id
                WHERE booking.id = ?""", String.class, booking);
        Browser admin = admin();

        for (String keyword : List.of(number.substring(number.length() - 4), number, email.toUpperCase())) {
            JsonNode found = search(admin, keyword, 200).get("bookings");
            assertThat(found.valueStream().map(item -> item.get("bookingId").asLong())).as(keyword).contains(booking);
        }
        assertThat(search(admin, "nobody@example.com", 200).get("bookings")).isEmpty();
        JsonNode item = search(admin, email, 200).get("bookings").get(0);
        assertThat(item.get("eventTitle").asString()).isEqualTo(TITLE);
        assertThat(item.get("liveTickets").asInt()).isEqualTo(2);
        search(junghoon, email, 401);
    }

    /** 스무 날 전에 산 표의 관람일이 모레다 — 문의한 어젯밤은 사흘 전이었다. */
    private void twoDaysBefore(long booking) {
        moveTo(saturday, LocalDate.now(KoreanTime.ZONE).plusDays(2).toString());
        jdbcTemplate.update("UPDATE booking SET paid_at = paid_at - interval '20 days' WHERE id = ?", booking);
    }

    private static OffsetDateTime yesterdayNight() {
        return LocalDate.now(KoreanTime.ZONE).minusDays(1).atTime(23, 55).atZone(KoreanTime.ZONE).toOffsetDateTime();
    }

    private JsonNode register(Browser admin, long booking, OffsetDateTime inquiredAt, int expectedStatus) throws Exception {
        return admin.send("POST", "/api/admin/bookings/" + booking + "/cancellation-inquiries",
                Map.of("inquiredAt", inquiredAt.toString(), "errorDescription", ERROR), expectedStatus);
    }

    private static JsonNode cancel(Browser admin, long inquiry, JsonNode choice, long expectedReturnAmount, int expectedStatus) throws Exception {
        long ticket = choice.get("ticketId").asLong();
        return admin.send("POST", INQUIRIES + inquiry + "/cancellation",
                Map.of("choices", List.of(Map.of("ticketId", ticket, "count", 1)), "expectedReturnAmount", expectedReturnAmount), expectedStatus);
    }

    private static JsonNode search(Browser browser, String keyword, int expectedStatus) throws Exception {
        return browser.send("POST", "/api/admin/bookings/search", Map.of("keyword", keyword), expectedStatus);
    }

    private long selfRefund(Browser audience) throws Exception {
        return refundOf(audience.send("GET", "/api/audience/events/" + publicAddress + "/cancellation", null, 200)
                .get("bookings").get(0).get("choices").get(0));
    }

    private static long refundOf(JsonNode choice) {
        return choice.get("tickets").get(0).get("refundAmount").asLong();
    }

    private static List<Long> waitingInquiries(Browser admin) throws Exception {
        return admin.send("GET", "/api/admin/work-queue", null, 200).get("items").valueStream()
                .filter(item -> item.get("kind").asString().equals("CANCELLATION_INQUIRY")).map(item -> item.get("targetId").asLong()).toList();
    }
}
