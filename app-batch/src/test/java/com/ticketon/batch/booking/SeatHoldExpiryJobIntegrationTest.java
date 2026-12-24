package com.ticketon.batch.booking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

import com.ticketon.common.KoreanTime;
import com.ticketon.common.MutableClock;
import java.time.LocalDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.scheduling.support.SimpleTriggerContext;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** 선점 만료 정리 작업을 직접 돌린다(#72 완료 조건). Docker가 없는 환경에서는 건너뛴다. */
@DisplayName("선점 만료 정리 작업 (진짜 PostgreSQL)")
class SeatHoldExpiryJobIntegrationTest extends BookingJobTestSupport {

    @Container
    @ServiceConnection
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    @Autowired
    private SeatHoldExpiryJob job;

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
        jdbcTemplate.update("INSERT INTO coupon_use (coupon_id, booking_id, audience_account_id, used_at, discount_kind, discount_value) "
                + "SELECT ?, id, audience_account_id, now(), 'RATE', 20 FROM booking WHERE id = ?", coupon, booking);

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
}
