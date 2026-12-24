package com.ticketon.batch.booking;

import static org.assertj.core.api.Assertions.assertThat;

import com.ticketon.common.KoreanTime;
import com.ticketon.common.MutableClock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.scheduling.support.SimpleTriggerContext;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** 3/14부터 사흘 저녁 공연의 전날 리마인더(#82 완료 조건). */
@DisplayName("공연 전날 리마인더 작업 (진짜 PostgreSQL)")
class DayBeforeReminderJobIntegrationTest extends BookingJobTestSupport {

    private static final LocalDate FIRST_DAY = LocalDate.of(2027, 3, 14);

    @Container
    @ServiceConnection
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    @Autowired
    private DayBeforeReminderJob job;

    private long second;
    private long third;

    @BeforeEach
    void addDays() {
        jdbcTemplate.update("DELETE FROM notification_send_record");
        second = sessionOn(FIRST_DAY.plusDays(1));
        third = sessionOn(FIRST_DAY.plusDays(2));
    }

    @Test
    @DisplayName("3일권을 가진 관객은 사흘 동안 날마다 한 통씩 받고, 같은 날 다시 돌아도 더 받지 않는다")
    void bundleHolderEveryDay() {
        long seoyeon = buyer();
        ticket(seoyeon, evening, second, third);
        ticket(seoyeon, evening);

        for (int day = 0; day < 3; day++) {
            runBefore(FIRST_DAY.plusDays(day));
            runBefore(FIRST_DAY.plusDays(day));

            assertThat(remindersTo(seoyeon)).hasSize(day + 1);
        }
        assertThat(remindersTo(seoyeon).getFirst()).contains("새벽의 끝", "2027년 3월 14일(일) 19:00", "새벽 소극장", "/tickets/", "캡처")
                .containsPattern("좌석: 스탠딩.*, 스탠딩");
        runBefore(FIRST_DAY.plusDays(3));
        assertThat(remindersTo(seoyeon)).hasSize(3);
    }

    @Test
    @DisplayName("설정을 껐거나 표를 취소했거나 그날을 포기한 관객, 취소된 회차의 관객에게는 가지 않는다")
    void whoDoesNotGet() {
        long turnedOff = buyer();
        ticket(turnedOff, evening);
        jdbcTemplate.update("""
                INSERT INTO audience_notification_preference (audience_account_id, preference, receives)
                VALUES (?, 'DAY_BEFORE_REMINDER', false)""", turnedOff);
        long cancelled = buyer();
        jdbcTemplate.update("UPDATE ticket SET cancelled_at = now(), cancellation_reason = 'AUDIENCE_CANCELLATION' WHERE id = ?",
                ticket(cancelled, evening));
        long forfeited = buyer();
        jdbcTemplate.update("UPDATE ticket_session SET forfeited_at = now() WHERE ticket_id = ? AND session_id = ?",
                ticket(forfeited, evening, second), evening);
        long secondNight = buyer();
        ticket(secondNight, second);
        jdbcTemplate.update("UPDATE event_session SET cancelled_at = now() WHERE id = ?", second);

        runBefore(FIRST_DAY);
        runBefore(FIRST_DAY.plusDays(1));

        assertThat(count("SELECT count(*) FROM notification_send_record")).isZero();
    }

    @Test
    @DisplayName("알린 뒤 연기된 회차는 새 날짜의 전날에 다시 알린다")
    void postponedAfterReminder() {
        long seoyeon = buyer();
        ticket(seoyeon, third);
        runBefore(FIRST_DAY.plusDays(2));

        jdbcTemplate.update("UPDATE event_date SET calendar_date = '2027-03-20' WHERE id = (SELECT date_id FROM event_session WHERE id = ?)", third);
        runBefore(LocalDate.of(2027, 3, 20));

        assertThat(remindersTo(seoyeon)).hasSize(2);
    }

    @Test
    @DisplayName("매일 한국 시각 낮 12시에 깨운다")
    void everyNoon() {
        SimpleTriggerContext context = new SimpleTriggerContext(MutableClock.at(LocalDateTime.of(2027, 3, 13, 11, 59)));

        assertThat(DayBeforeReminderJob.trigger().nextExecution(context)).isEqualTo(KoreanTime.toInstant(LocalDateTime.of(2027, 3, 13, 12, 0)));
    }

    private void runBefore(LocalDate sessionDate) {
        MUTABLE_CLOCK.moveTo(sessionDate.minusDays(1).atTime(LocalTime.NOON));
        job.run();
    }

    private long sessionOn(LocalDate date) {
        long dateId = insert("INSERT INTO event_date (event_id, calendar_date) VALUES (?, ?) RETURNING id", play, date);
        return insert("INSERT INTO event_session (event_id, date_id, start_time, end_time, price_adjustment_kind) "
                + "VALUES (?, ?, '19:00', '21:00', 'NONE') RETURNING id", play, dateId);
    }

    private long buyer() {
        return count("SELECT audience_account_id FROM seat_hold WHERE id = ?", hold("SEAT_SELECTION"));
    }

    /** 그 회차들의 스탠딩 표 한 장. 여럿이면 묶음권이다. */
    private long ticket(long audience, long... sessions) {
        String key = UUID.randomUUID().toString().replace("-", "");
        jdbcTemplate.update("UPDATE seat_hold SET status = 'EXPIRED' WHERE audience_account_id = ?", audience);
        long hold = insert("INSERT INTO seat_hold (event_id, audience_account_id, status, timer_stage, expires_at) "
                + "VALUES (?, ?, 'EXPIRED', 'SEAT_SELECTION', now()) RETURNING id", play, audience);
        long booking = insert("""
                INSERT INTO booking (booking_number, event_id, audience_account_id, seat_hold_id, age_group, requested_at, status, payment_key,
                    approval_requested_at, paid_at)
                VALUES (left(upper(?), 12), ?, ?, ?, 'TWENTIES', now(), 'PAID', ?, now(), now()) RETURNING id""", key, play, audience, hold, key);
        long ticket = insert("""
                INSERT INTO ticket (event_id, parent_kind, parent_id, parent_number, sequence, zone_id, base_price, discount_kind, discount_amount,
                    partially_refunded_amount, exempt_postponement, exempt_venue_change, exempt_session_time_change, exempt_performer_change,
                    compensated_on_cancel, qr_key)
                VALUES (?, 'BOOKING', ?, left(upper(?), 12), 1, ?, 30000, 'NONE', 0, 0, false, false, false, false, false, ?) RETURNING id""",
                play, booking, key, standing, key);
        for (int position = 1; position <= sessions.length; position++) {
            jdbcTemplate.update("INSERT INTO ticket_session (ticket_id, position, session_id, event_id, purchased_price) VALUES (?, ?, ?, ?, ?)",
                    ticket, position, sessions[position - 1], play, 30_000 / sessions.length);
        }
        return ticket;
    }

    /** 문자는 알림함에 같은 글로 남는다. */
    private List<String> remindersTo(long audience) {
        assertThat(count("""
                SELECT count(*) FROM notification_send_record record JOIN audience_account account ON record.recipient_address = account.phone_number
                WHERE account.id = ? AND record.kind = 'DAY_BEFORE_REMINDER' AND record.channel = 'SMS'""", audience))
                .isEqualTo(count("SELECT count(*) FROM audience_notification_inbox WHERE audience_account_id = ?", audience));
        return jdbcTemplate.queryForList("SELECT title || E'\\n' || body FROM audience_notification_inbox WHERE audience_account_id = ? ORDER BY id",
                String.class, audience);
    }
}
