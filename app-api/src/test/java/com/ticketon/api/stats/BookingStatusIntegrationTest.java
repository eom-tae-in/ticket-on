package com.ticketon.api.stats;

import static org.assertj.core.api.Assertions.assertThat;

import com.ticketon.api.booking.BoughtTicketsTestSupport;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;

/** 예매 현황(#115)과 연령대 통계(#116)를 서버 전체와 진짜 PostgreSQL로 본다 — R석 8석과 스탠딩 3석, 토요일과 일요일 두 회차. */
@DisplayName("예매 현황 (진짜 PostgreSQL · 실제 서버)")
class BookingStatusIntegrationTest extends BoughtTicketsTestSupport {

    @Container
    @ServiceConnection
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    private JsonNode status() throws Exception {
        return junghoon.send("GET", eventPath + "/booking-status", null, 200);
    }

    private static List<Integer> numbersOf(JsonNode seats) {
        return List.of(seats.get("soldCount").asInt(), seats.get("sellableCount").asInt(), seats.get("remainingCount").asInt(),
                seats.get("invitedCount").asInt(), seats.get("withheldCount").asInt());
    }

    @Test
    @DisplayName("판매와 초대를 나눠 세고, 결제 대기는 빼고, 취소하면 판매에서 빠진다. 오늘 판매는 한국 날짜가 바뀌면 0이 된다")
    void counts() throws Exception {
        List<Long> pressSeats = seats.subList(6, 8);
        junghoon.send("PUT", eventPath + "/staff-seats/exclusion", Map.of("seatIds", pressSeats, "excluded", true), 200);
        issueCoupon("SPRING10", 10, 100);
        openSales();
        junghoon.send("POST", eventPath + "/invitations", Map.of("kind", "GROUP", "sessionIds", List.of(saturday), "delivery", "COPY_LINK",
                "guests", List.of(Map.of("recipient", "기자석", "seatIds", pressSeats.subList(0, 1)))), 201);
        Browser seoyeon = audience();
        buy(seoyeon, holdSeats(seoyeon, 3));
        Browser waiting = audience();
        long unpaid = start(waiting, saturday).get("holdId").asLong();
        chooseStanding(waiting, unpaid, 2, 200);
        requestPayment(waiting, unpaid, null, 201);

        JsonNode status = status();

        assertThat(numbersOf(status.get("seats"))).containsExactly(3, 18, 13, 1, 4);
        assertThat(status.get("soldTodayCount").asInt()).isEqualTo(3);
        assertThat(status.get("netSalesWon").asLong()).isEqualTo(150_000);
        JsonNode evening = status.get("sessions").get(0);
        assertThat(evening.get("sessionId").asLong()).isEqualTo(saturday);
        assertThat(evening.get("state").asString()).isEqualTo("ON_SALE");
        assertThat(numbersOf(evening.get("seats"))).containsExactly(3, 9, 4, 1, 2);
        assertThat(evening.get("zones")).extracting(zone -> zone.get("name").asString() + numbersOf(zone.get("seats")))
                .containsExactly("R석[3, 6, 3, 1, 2]", "스탠딩[0, 3, 1, 0, 0]");
        assertThat(status.get("zones")).extracting(zone -> zone.get("name").asString() + numbersOf(zone.get("seats")))
                .containsExactly("R석[3, 12, 9, 1, 4]", "스탠딩[0, 6, 4, 0, 0]");
        assertThat(status.get("coupons")).singleElement().satisfies(coupon -> {
            assertThat(coupon.get("code").asString()).isEqualTo("SPRING10");
            assertThat(coupon.get("usedCount").asInt()).isZero();
        });
        assertThat(status.toString()).doesNotContain("김서연");
        assertThat(seoyeon.exchange("GET", eventPath + "/booking-status", null).statusCode()).isIn(401, 403);

        jdbcTemplate.update("""
                UPDATE booking SET paid_at =
                    date_trunc('day', now() AT TIME ZONE 'Asia/Seoul') AT TIME ZONE 'Asia/Seoul' - interval '1 second'
                WHERE event_id = ? AND status = 'PAID'""", eventId);
        assertThat(status().get("soldTodayCount").asInt()).isZero();

        jdbcTemplate.update("""
                UPDATE ticket SET cancelled_at = now(), cancellation_reason = 'AUDIENCE_CANCELLATION'
                WHERE event_id = ? AND parent_kind = 'BOOKING' AND sequence = 1""", eventId);
        assertThat(numbersOf(status().get("seats")).getFirst()).isEqualTo(2);
    }

    @Test
    @DisplayName("남은 자리가 없으면 매진, 판매를 멈추면 판매 중단, 회차를 취소하면 취소로 보이고 전체에서 빠진다")
    void sessionStates() throws Exception {
        openSales();
        jdbcTemplate.update("UPDATE quantity_zone_stock SET staff_reserved_count = capacity WHERE event_id = ? AND session_id = ?", eventId,
                saturday);
        Browser seoyeon = audience();
        holdSeats(seoyeon, 4);
        holdSeatsOfOthers();
        assertThat(statesNow()).containsExactly("SOLD_OUT", "ON_SALE");

        junghoon.send("POST", eventPath + "/sales/pause", Map.of("reason", "배우 부상 확인 중"), 200);
        assertThat(statesNow()).containsExactly("SOLD_OUT", "PAUSED");

        jdbcTemplate.update("UPDATE event_session SET cancelled_at = now() WHERE id = ?", sunday);
        assertThat(statesNow()).containsExactly("SOLD_OUT", "CANCELLED");
        assertThat(numbersOf(status().get("seats")).get(1)).isEqualTo(8);
    }

    private void holdSeatsOfOthers() throws Exception {
        Browser other = audience();
        long hold = start(other, saturday).get("holdId").asLong();
        for (long seat : seats.subList(4, 8)) {
            other.send("PUT", seatPath(hold, seat), null, 200);
        }
    }

    private List<String> statesNow() throws Exception {
        return status().get("sessions").valueStream().map(session -> session.get("state").asString()).toList();
    }

    @Test
    @DisplayName("연령대는 산 사람이 30명일 때부터 비율만 보인다. 석 장을 산 사람도 한 명이고, 회차는 회차대로 30명을 채워야 보인다")
    void ageGroups() throws Exception {
        openSales();
        Browser seoyeon = audience();
        buy(seoyeon, holdSeats(seoyeon, 3));
        for (int i = 0; i < 28; i++) {
            addBooker(i % 2 == 0 ? saturday : sunday, i < 14 ? "THIRTIES" : "FIFTIES_AND_OVER");
        }
        assertThat(status().hasNonNull("ageGroups")).isFalse();

        addBooker(sunday, "THIRTIES");

        JsonNode status = status();
        JsonNode ageGroups = status.get("ageGroups");
        assertThat(ageGroups.propertyNames()).containsExactlyInAnyOrder("bookerCount", "teensPercent", "twentiesPercent", "thirtiesPercent",
                "fortiesPercent", "fiftiesAndOverPercent");
        assertThat(ageGroups.get("bookerCount").asInt()).isEqualTo(30);
        assertThat(ageGroups.get("twentiesPercent").asInt()).isEqualTo(3);
        assertThat(ageGroups.get("thirtiesPercent").asInt()).isEqualTo(50);
        assertThat(ageGroups.get("fiftiesAndOverPercent").asInt()).isEqualTo(47);
        assertThat(ageGroups.get("teensPercent").asInt()).isZero();
        assertThat(status.get("sessions").valueStream().map(session -> session.hasNonNull("ageGroups"))).containsExactly(false, false);
    }

    /** 스탠딩 한 장을 산 관객 — 화면을 거치지 않고 표에 바로 넣는다. */
    private void addBooker(long sessionId, String ageGroup) {
        String key = UUID.randomUUID().toString().replace("-", "");
        jdbcTemplate.update("""
                WITH account AS (
                    INSERT INTO audience_account (status, name, birth_date, email, email_lowercase, phone_number, password_hash,
                        signed_up_at, email_verified_at)
                    SELECT 'ACTIVE', name, birth_date, ? || '@example.com', ? || '@example.com', '010' || lpad(max_id::text, 8, '0'),
                        password_hash, now(), now()
                    FROM (SELECT *, max(id) OVER () AS max_id FROM audience_account) one ORDER BY id LIMIT 1 RETURNING id),
                hold AS (
                    INSERT INTO seat_hold (event_id, audience_account_id, status, timer_stage, expires_at)
                    SELECT ?, id, 'EXPIRED', 'SEAT_SELECTION', now() FROM account RETURNING id, event_id, audience_account_id),
                paid AS (
                    INSERT INTO booking (booking_number, event_id, audience_account_id, seat_hold_id, age_group, requested_at, status,
                        payment_key, approval_requested_at, paid_at)
                    SELECT left(upper(?), 12), event_id, audience_account_id, id, ?, now(), 'PAID', ?, now(), now() FROM hold
                    RETURNING id, event_id, booking_number),
                issued AS (
                    INSERT INTO ticket (event_id, parent_kind, parent_id, parent_number, sequence, zone_id, base_price, discount_kind,
                        discount_amount, partially_refunded_amount, exempt_postponement, exempt_venue_change, exempt_session_time_change,
                        exempt_performer_change, compensated_on_cancel, qr_key)
                    SELECT event_id, 'BOOKING', id, booking_number, 1, ?, 30000, 'NONE', 0, 0, false, false, false, false, false, ?
                    FROM paid RETURNING id, event_id)
                INSERT INTO ticket_session (ticket_id, position, session_id, event_id, purchased_price)
                SELECT id, 1, ?, event_id, 30000 FROM issued""", key, key, eventId, key, ageGroup, key, standing, key, sessionId);
    }
}
