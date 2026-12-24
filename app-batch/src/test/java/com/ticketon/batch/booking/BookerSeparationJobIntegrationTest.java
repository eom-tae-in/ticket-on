package com.ticketon.batch.booking;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** 5년 지난 예매의 관객 연결 끊기(#84 완료 조건). */
@DisplayName("5년 지난 예매의 관객 연결 끊기 (진짜 PostgreSQL)")
class BookerSeparationJobIntegrationTest extends BookingJobTestSupport {

    /** 회차는 2027-03-14 하루다. */
    private static final LocalDate FIVE_YEARS_LATER = LocalDate.of(2032, 3, 14);

    @Container
    @ServiceConnection
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    @Autowired
    private BookerSeparationJob job;

    @Test
    @DisplayName("끝난 날부터 5년이 지난 다음 날 누가 샀는지만 지운다 — 계정은 그대로고 예매 기록과 예매자 수도 그대로다")
    void separatesAfterFiveYears() {
        long hold = hold("SEAT_SELECTION");
        long booking = booking(hold, heldSeat(hold, 1, false), "NEEDS_CONFIRMATION");
        jdbcTemplate.update("UPDATE booking SET status = 'PAID', paid_at = now() WHERE id = ?", booking);
        long another = hold("SEAT_SELECTION");
        long audience = count("SELECT audience_account_id FROM booking WHERE id = ?", booking);

        runOn(FIVE_YEARS_LATER);
        assertThat(count("SELECT audience_account_id FROM booking WHERE id = ?", booking)).isEqualTo(audience);

        runOn(FIVE_YEARS_LATER.plusDays(1));
        long separated = count("SELECT audience_account_id FROM booking WHERE id = ?", booking);
        assertThat(separated).isNotEqualTo(audience);
        assertThat(count("SELECT audience_account_id FROM seat_hold WHERE id = ?", hold)).isEqualTo(separated);
        assertThat(count("SELECT audience_account_id FROM seat_hold WHERE id = ?", another)).isNotEqualTo(separated);
        assertThat(count("SELECT count(*) FROM audience_account WHERE id = ? AND status = 'WITHDRAWN' AND name IS NULL", separated)).isEqualTo(1);
        assertThat(count("SELECT count(*) FROM audience_account WHERE id = ? AND status = 'ACTIVE' AND name IS NOT NULL", audience)).isEqualTo(1);
        assertThat(count("SELECT count(*) FROM booking WHERE id = ? AND status = 'PAID' AND age_group = 'TWENTIES'", booking)).isEqualTo(1);

        long accounts = count("SELECT count(*) FROM audience_account");
        runOn(FIVE_YEARS_LATER.plusDays(2));
        assertThat(count("SELECT count(*) FROM audience_account")).as("다시 돌아도 새로 만들지 않는다").isEqualTo(accounts);
    }

    private void runOn(LocalDate date) {
        MUTABLE_CLOCK.moveTo(date.atTime(4, 0));
        job.run();
    }
}
