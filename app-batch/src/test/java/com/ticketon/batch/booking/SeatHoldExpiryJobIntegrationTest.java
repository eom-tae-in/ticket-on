package com.ticketon.batch.booking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

import com.ticketon.batch.TicketOnBatchApplication;
import com.ticketon.common.KoreanTime;
import com.ticketon.common.MutableClock;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.support.SimpleTriggerContext;
import org.springframework.test.context.bean.override.convention.TestBean;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * 배치 서버를 진짜 PostgreSQL로 띄우고 선점 만료 정리 작업을 직접 돌린다(#72 완료 조건). 극단 새벽(docs/15 박정훈)의 연극 한 회차 — S석 네 자리와 스탠딩
 * 열 자리, 한 장짜리 조기예매. 관객은 3/1 20:00에 고르기 시작했다. 시각은 시계를 옮겨 정한다. Docker가 없는 환경에서는 건너뛴다.
 */
@SpringBootTest(classes = TicketOnBatchApplication.class, webEnvironment = WebEnvironment.NONE,
        properties = {"spring.flyway.enabled=true", "ticketon.batch.scheduling.enabled=false"})
@Testcontainers(disabledWithoutDocker = true)
@DisplayName("선점 만료 정리 작업 (진짜 PostgreSQL)")
class SeatHoldExpiryJobIntegrationTest {

    private static final LocalDateTime STARTED_AT = LocalDateTime.of(2027, 3, 1, 20, 0);

    private static final MutableClock MUTABLE_CLOCK = MutableClock.at(STARTED_AT);

    @Container
    @ServiceConnection
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    @TestBean(name = "clock")
    private Clock clock;

    @Autowired
    private SeatHoldExpiryJob job;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    private long play;
    private long evening;
    private long reserved;
    private long standing;
    private long block;
    private long earlyBird;

    static Clock clock() {
        return MUTABLE_CLOCK;
    }

    @BeforeEach
    void storePlay() {
        jdbcTemplate.execute("TRUNCATE organizer, staff_account, audience_account CASCADE");
        long organizer = insert("INSERT INTO organizer (name, status) VALUES ('극단 새벽', 'ACTIVE') RETURNING id");
        play = insert("""
                INSERT INTO event (organizer_id, public_address, status, title, event_type, category_id, introduction, venue_name,
                    venue_address, visibility, booking_opened_at, booking_close_lead_minutes, checkin_open_lead_minutes, max_seats_per_selection,
                    max_tickets_per_person, tickets_per_person_basis, session_choice, reentry, minimum_age, wizard_progress_step, last_modified_at)
                VALUES (?, ?, 'ON_SALE', '새벽의 끝', 'PERFORMANCE', (SELECT id FROM event_category WHERE event_type = 'PERFORMANCE' AND name = '연극'),
                    '신작입니다.', '새벽 소극장', '서울특별시 종로구 대학로 1', 'PUBLIC', '2027-02-01Z', 60, 60, 4, 4, 'PER_DATE', 'NONE', 'NOT_ALLOWED', 0, 'PRICING',
                    now()) RETURNING id""", organizer, UUID.randomUUID().toString().replace("-", ""));
        jdbcTemplate.update("INSERT INTO event_schedule (event_id, session_mode) VALUES (?, 'TIMED')", play);
        long date = insert("INSERT INTO event_date (event_id, calendar_date) VALUES (?, '2027-03-14') RETURNING id", play);
        evening = insert("INSERT INTO event_session (event_id, date_id, start_time, end_time, price_adjustment_kind) "
                + "VALUES (?, ?, '19:00', '21:00', 'NONE') RETURNING id", play, date);
        reserved = insert("INSERT INTO event_zone (event_id, kind, name, color, base_price) VALUES (?, 'DESIGNATED', 'S석', '#FFAA00', 50000) "
                + "RETURNING id", play);
        standing = insert("INSERT INTO event_zone (event_id, kind, name, color, base_price, capacity) "
                + "VALUES (?, 'QUANTITY', '스탠딩', '#30A46C', 30000, 10) RETURNING id", play);
        block = insert("INSERT INTO event_block (event_id, name, row_count, column_count, position_x, position_y, angle_degrees) "
                + "VALUES (?, '1층', 1, 4, 0, 0, 0) RETURNING id", play);
        jdbcTemplate.update("INSERT INTO quantity_zone_stock (session_id, zone_id, event_id, capacity, sold_count, held_count, "
                + "staff_reserved_count, invited_count) VALUES (?, ?, ?, 10, 0, 0, 0, 0)", evening, standing, play);
        earlyBird = insert("INSERT INTO early_bird (event_id, discount_kind, discount_value, starts_at, ends_at, quantity, claimed_count, "
                + "highest_urgency_reached, single_session_excluded) VALUES (?, 'RATE', 30, '2027-02-01Z', '2027-03-10Z', 1, 1, 'ALMOST_GONE', "
                + "false) RETURNING id", play);
    }

    @Test
    @DisplayName("10분이 지나면 좌석은 빈자리가 되고 조기예매 사용 수는 그대로다. 그 1초 전에는 그대로 둔다")
    void releasesSeatsButNotEarlyBird() {
        long hold = hold("SEAT_SELECTION");
        long discounted = heldSeat(hold, 1, true);
        long regular = heldSeat(hold, 2, false);

        runAt(STARTED_AT.plusMinutes(10).minusSeconds(1));
        assertThat(seatStatus(discounted)).isEqualTo("HELD");
        assertThat(holdStatus(hold)).isEqualTo("ACTIVE");

        runAt(STARTED_AT.plusMinutes(10));

        assertThat(seatStatus(discounted)).isEqualTo("AVAILABLE");
        assertThat(seatStatus(regular)).isEqualTo("AVAILABLE");
        assertThat(holdStatus(hold)).isEqualTo("EXPIRED");
        assertThat(count("SELECT count(*) FROM seat_hold_ticket WHERE hold_id = ?", hold)).isZero();
        assertThat(count("SELECT claimed_count FROM early_bird WHERE id = ?", earlyBird)).isEqualTo(1);
    }

    @Test
    @DisplayName("수량형은 잡은 만큼만 돌아오고, 남이 잡은 수는 그대로다")
    void releasesQuantity() {
        long gone = hold("SEAT_SELECTION");
        heldStanding(gone, 3);
        jdbcTemplate.update("UPDATE quantity_zone_stock SET held_count = held_count + 2 WHERE session_id = ?", evening);

        runAt(STARTED_AT.plusMinutes(11));

        assertThat(holdStatus(gone)).isEqualTo("EXPIRED");
        assertThat(count("SELECT held_count FROM quantity_zone_stock WHERE session_id = ?", evening)).isEqualTo(2);
    }

    @Test
    @DisplayName("결제창을 열고 돌아오지 않으면 결제 대기 예매 건을 실패로 끝내고 자리와 쿠폰 사용 수를 돌려놓는다")
    void releasesAbandonedPayment() {
        long hold = hold("PAYMENT");
        long seat = heldSeat(hold, 1, false);
        long booking = booking(hold, seat, "AWAITING_PAYMENT");
        long coupon = insert("INSERT INTO coupon (event_id, code, discount_kind, discount_value, usage_limit, one_per_person, valid_from, valid_until, "
                + "used_count) VALUES (?, 'SPRING20', 'RATE', 20, 10, true, '2027-02-01Z', '2027-03-10Z', 1) RETURNING id", play);
        jdbcTemplate.update("INSERT INTO coupon_use (coupon_id, booking_id, audience_account_id, used_at) "
                + "SELECT ?, id, audience_account_id, now() FROM booking WHERE id = ?", coupon, booking);

        runAt(STARTED_AT.plusMinutes(10).minusSeconds(1));
        assertThat(holdStatus(hold)).isEqualTo("ACTIVE");

        runAt(STARTED_AT.plusMinutes(10));

        assertThat(holdStatus(hold)).isEqualTo("EXPIRED");
        assertThat(seatStatus(seat)).isEqualTo("AVAILABLE");
        assertThat(jdbcTemplate.queryForMap("SELECT status, failure_code FROM booking WHERE id = ?", booking))
                .containsEntry("status", "FAILED").containsEntry("failure_code", "PAYMENT_ABANDONED");
        assertThat(count("SELECT used_count FROM coupon WHERE id = ?", coupon)).isZero();
    }

    @Test
    @DisplayName("승인 결과를 모르는 예매 건이 있으면 시간이 지나도 자리를 풀지 않는다")
    void leavesUnconfirmedPaymentAlone() {
        long hold = hold("PAYMENT");
        long seat = heldSeat(hold, 1, false);
        booking(hold, seat, "NEEDS_CONFIRMATION");

        runAt(STARTED_AT.plusHours(1));

        assertThat(holdStatus(hold)).isEqualTo("ACTIVE");
        assertThat(seatStatus(seat)).isEqualTo("HELD");
    }

    @Test
    @DisplayName("한 선점에서 실패해도 나머지는 풀고, 실패한 선점 id를 담아 알린다")
    void oneFailureDoesNotBlockOthers() {
        long broken = hold("SEAT_SELECTION");
        long lostSeat = heldSeat(broken, 1, false);
        jdbcTemplate.update("UPDATE seat_stock SET status = 'AVAILABLE', hold_id = NULL WHERE seat_id = ?", lostSeat);
        long hold = hold("SEAT_SELECTION");
        long seat = heldSeat(hold, 2, false);
        MUTABLE_CLOCK.moveTo(STARTED_AT.plusMinutes(10));

        assertThatIllegalStateException().isThrownBy(job::run).withMessageContaining("[" + broken + "]");

        assertThat(seatStatus(seat)).isEqualTo("AVAILABLE");
        assertThat(holdStatus(hold)).isEqualTo("EXPIRED");
        assertThat(holdStatus(broken)).isEqualTo("ACTIVE");
    }

    @Test
    @DisplayName("매 분 0초에 깨운다")
    void everyMinute() {
        SimpleTriggerContext context = new SimpleTriggerContext(MutableClock.at(STARTED_AT.minusSeconds(20)));

        assertThat(SeatHoldExpiryJob.trigger().nextExecution(context)).isEqualTo(KoreanTime.toInstant(STARTED_AT));
    }

    private void runAt(LocalDateTime koreanTime) {
        MUTABLE_CLOCK.moveTo(koreanTime);
        job.run();
    }

    /** 관객 한 명이 20:00에 연 선점 — 10분 뒤 끝난다. */
    private long hold(String stage) {
        String unique = UUID.randomUUID().toString().substring(0, 8);
        long audience = insert("""
                INSERT INTO audience_account (status, name, birth_date, email, email_lowercase, phone_number, password_hash, signed_up_at,
                    email_verified_at)
                VALUES ('ACTIVE', '김서연', '1999-05-01', ?, ?, ?, '{test}hashed-password', now(), now()) RETURNING id""",
                unique + "@example.com", unique + "@example.com", "010%08d".formatted(count("SELECT count(*) FROM audience_account")));
        OffsetDateTime expiresAt = STARTED_AT.plusMinutes(10).atZone(KoreanTime.ZONE).toOffsetDateTime();
        long hold = insert("INSERT INTO seat_hold (event_id, audience_account_id, status, timer_stage, expires_at, selection_time_left_millis) "
                + "VALUES (?, ?, 'ACTIVE', ?, ?, ?) RETURNING id", play, audience, stage, expiresAt, stage.equals("PAYMENT") ? 60_000L : null);
        jdbcTemplate.update("INSERT INTO seat_hold_session (hold_id, session_id, event_id) VALUES (?, ?, ?)", hold, evening, play);
        return hold;
    }

    /** 그 선점의 좌석 하나로 만든 예매 건. */
    private long booking(long hold, long seat, String status) {
        long booking = insert("INSERT INTO booking (booking_number, event_id, audience_account_id, seat_hold_id, age_group, requested_at, status, "
                + "payment_key, approval_requested_at) SELECT '482915060091', event_id, audience_account_id, id, 'TWENTIES', now(), ?, 'toss-key', now() FROM seat_hold WHERE id = ? RETURNING id", status, hold);
        jdbcTemplate.update("INSERT INTO booking_ticket (booking_id, sequence, event_id, zone_id, seat_id, base_price, discount_kind, "
                + "discount_amount) VALUES (?, 1, ?, ?, ?, 50000, 'NONE', 0)", booking, play, reserved, seat);
        jdbcTemplate.update("INSERT INTO booking_ticket_session (booking_id, sequence, position, event_id, session_id, price) "
                + "VALUES (?, 1, 1, ?, ?, 50000)", booking, play, evening);
        return booking;
    }

    private long heldSeat(long hold, int seatNumber, boolean withEarlyBird) {
        long seat = insert("INSERT INTO event_seat (event_id, block_id, seat_row, seat_number, zone_id, attribute, active) "
                + "VALUES (?, ?, 1, ?, ?, 'GENERAL', true) RETURNING id", play, block, seatNumber, reserved);
        jdbcTemplate.update("INSERT INTO seat_stock (session_id, seat_id, event_id, status, hold_id, invited_on_excluded_seat) "
                + "VALUES (?, ?, ?, 'HELD', ?, false)", evening, seat, play, hold);
        jdbcTemplate.update("INSERT INTO seat_hold_ticket (hold_id, sequence_number, event_id, zone_id, seat_id, base_price, early_bird_id, "
                + "discount_kind, discount_value, regular_price_confirmation) VALUES (?, ?, ?, ?, ?, 50000, ?, ?, ?, 'NOT_NEEDED')", hold, seatNumber,
                play, reserved, seat, withEarlyBird ? earlyBird : null, withEarlyBird ? "RATE" : null, withEarlyBird ? 30 : null);
        return seat;
    }

    private void heldStanding(long hold, int count) {
        for (int order = 0; order < count; order++) {
            jdbcTemplate.update("INSERT INTO seat_hold_ticket (hold_id, sequence_number, event_id, zone_id, base_price, regular_price_confirmation) "
                    + "VALUES (?, ?, ?, ?, 30000, 'NOT_NEEDED')", hold, order, play, standing);
        }
        jdbcTemplate.update("UPDATE quantity_zone_stock SET held_count = held_count + ? WHERE session_id = ?", count, evening);
    }

    private String seatStatus(long seatId) {
        return jdbcTemplate.queryForObject("SELECT status FROM seat_stock WHERE seat_id = ?", String.class, seatId);
    }

    private String holdStatus(long holdId) {
        return jdbcTemplate.queryForObject("SELECT status FROM seat_hold WHERE id = ?", String.class, holdId);
    }

    private long count(String sql, Object... values) {
        Long count = jdbcTemplate.queryForObject(sql, Long.class, values);
        assertThat(count).isNotNull();
        return count;
    }

    private long insert(String sql, Object... values) {
        return count(sql, values);
    }
}
