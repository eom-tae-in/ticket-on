package com.ticketon.batch.event;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

import com.ticketon.batch.TicketOnBatchApplication;
import com.ticketon.common.KoreanTime;
import com.ticketon.common.MutableClock;
import java.time.Clock;
import java.time.Instant;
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
 * 배치 서버를 진짜 PostgreSQL로 띄우고 상태 자동 전환 작업을 직접 돌린다(#59 완료 조건). 극단 새벽(docs/15 박정훈)의 연극 — 3/1 20:00 오픈, 3/14
 * 19:00~21:00 한 회차, 예매 종료는 1시간 전인 18:00이다. 시각은 시계를 옮겨 정한다. Docker가 없는 환경에서는 건너뛴다.
 */
@SpringBootTest(classes = TicketOnBatchApplication.class, webEnvironment = WebEnvironment.NONE,
        properties = {"spring.flyway.enabled=true", "ticketon.batch.scheduling.enabled=false"})
@Testcontainers(disabledWithoutDocker = true)
@DisplayName("행사 상태 자동 전환 작업 (진짜 PostgreSQL)")
class EventStatusTransitionJobIntegrationTest {

    private static final LocalDateTime OPENS_AT = LocalDateTime.of(2027, 3, 1, 20, 0);
    private static final LocalDateTime BOOKING_CLOSES_AT = LocalDateTime.of(2027, 3, 14, 18, 0);
    private static final LocalDateTime ENDS_AT = LocalDateTime.of(2027, 3, 14, 21, 0);

    private static final MutableClock MUTABLE_CLOCK = MutableClock.at(OPENS_AT);

    @Container
    @ServiceConnection
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    @TestBean(name = "clock")
    private Clock clock;

    @Autowired
    private EventStatusTransitionJob job;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    private long organizer;

    static Clock clock() {
        return MUTABLE_CLOCK;
    }

    @BeforeEach
    void storeOrganizer() {
        jdbcTemplate.execute("TRUNCATE organizer, staff_account CASCADE");
        organizer = insert("INSERT INTO organizer (name, status) VALUES ('극단 새벽', 'ACTIVE') RETURNING id");
    }

    @Test
    @DisplayName("오픈 1분 전에는 판매 대기, 오픈 시각에 판매 중, 예매 종료에 판매 종료, 공연이 끝나면 행사 종료가 되고 공연이 끝난 시각이 남는다")
    void followsTime() {
        long play = play("AWAITING_OPEN");

        assertThat(statusAfterRunAt(play, OPENS_AT.minusMinutes(1))).isEqualTo("AWAITING_OPEN");
        assertThat(statusAfterRunAt(play, OPENS_AT)).isEqualTo("ON_SALE");
        assertThat(statusAfterRunAt(play, BOOKING_CLOSES_AT.minusMinutes(1))).isEqualTo("ON_SALE");
        assertThat(statusAfterRunAt(play, BOOKING_CLOSES_AT)).isEqualTo("SALES_CLOSED");
        assertThat(statusAfterRunAt(play, ENDS_AT.plusMinutes(7))).isEqualTo("ENDED");
        assertThat(endedAt(play)).isEqualTo(KoreanTime.toInstant(ENDS_AT));
    }

    @Test
    @DisplayName("판매 중단 중이어도 예매 종료가 지나면 판매 종료가 되고, 그 전에는 중단 그대로다")
    void timeWinsOverPause() {
        long play = play("SALES_PAUSED");

        assertThat(statusAfterRunAt(play, BOOKING_CLOSES_AT.minusMinutes(1))).isEqualTo("SALES_PAUSED");
        assertThat(statusAfterRunAt(play, BOOKING_CLOSES_AT)).isEqualTo("SALES_CLOSED");
    }

    @Test
    @DisplayName("작업이 멈췄다 공연 뒤에 다시 돌면 한 번에 행사 종료가 되고, 작성 중인 행사는 건드리지 않는다")
    void catchesUp() {
        long play = play("AWAITING_OPEN");
        long draft = play("DRAFT");

        assertThat(statusAfterRunAt(play, ENDS_AT.plusDays(2))).isEqualTo("ENDED");
        assertThat(endedAt(play)).isEqualTo(KoreanTime.toInstant(ENDS_AT));
        assertThat(status(draft)).isEqualTo("DRAFT");
    }

    @Test
    @DisplayName("한 행사에서 실패해도 나머지 행사는 제시각에 열리고, 실패한 행사 id를 담아 알린다")
    void oneFailureDoesNotBlockOthers() {
        long broken = play("AWAITING_OPEN");
        jdbcTemplate.update("DELETE FROM event_session WHERE event_id = ?", broken);
        jdbcTemplate.update("DELETE FROM event_date WHERE event_id = ?", broken);
        jdbcTemplate.update("DELETE FROM event_schedule WHERE event_id = ?", broken);
        long play = play("AWAITING_OPEN");
        MUTABLE_CLOCK.moveTo(OPENS_AT);

        assertThatIllegalStateException().isThrownBy(job::run).withMessageContaining("[" + broken + "]");

        assertThat(status(play)).isEqualTo("ON_SALE");
        assertThat(status(broken)).isEqualTo("AWAITING_OPEN");
    }

    @Test
    @DisplayName("매 분 0초에 깨운다")
    void everyMinute() {
        SimpleTriggerContext context = new SimpleTriggerContext(MutableClock.at(OPENS_AT.minusSeconds(20)));

        assertThat(EventStatusTransitionJob.trigger().nextExecution(context)).isEqualTo(KoreanTime.toInstant(OPENS_AT));
    }

    private String statusAfterRunAt(long eventId, LocalDateTime koreanTime) {
        MUTABLE_CLOCK.moveTo(koreanTime);
        job.run();
        return status(eventId);
    }

    private String status(long eventId) {
        return jdbcTemplate.queryForObject("SELECT status FROM event WHERE id = ?", String.class, eventId);
    }

    private Instant endedAt(long eventId) {
        OffsetDateTime endedAt = jdbcTemplate.queryForObject("SELECT ended_at FROM event WHERE id = ?", OffsetDateTime.class, eventId);
        assertThat(endedAt).isNotNull();
        return endedAt.toInstant();
    }

    private long play(String status) {
        OffsetDateTime opensAt = OPENS_AT.atZone(KoreanTime.ZONE).toOffsetDateTime();
        long eventId = insert("""
                INSERT INTO event (organizer_id, public_address, status, title, event_type, category_id, introduction, venue_name,
                    venue_address, visibility, booking_opens_at, booking_opened_at, booking_close_lead_minutes, checkin_open_lead_minutes,
                    max_seats_per_selection, max_tickets_per_person, tickets_per_person_basis, session_choice, reentry,
                    minimum_age, wizard_progress_step, last_modified_at)
                VALUES (?, ?, ?, '새벽의 끝', 'PERFORMANCE', (SELECT id FROM event_category WHERE event_type = 'PERFORMANCE' AND name = '연극'),
                    '신작입니다.', '새벽 소극장', '서울특별시 종로구 대학로 1', 'PUBLIC', ?, ?, 60, 60, 4, 4, 'PER_DATE', 'NONE', 'NOT_ALLOWED',
                    0, 'PRICING', now()) RETURNING id""", organizer, UUID.randomUUID().toString().replace("-", ""), status, opensAt,
                status.equals("SALES_PAUSED") ? opensAt : null);
        jdbcTemplate.update("INSERT INTO event_cancellation_fee_tier (event_id, from_days_before, deduction_rate_percent) VALUES (?, 10, 0), "
                + "(?, 7, 10), (?, 3, 20), (?, 1, 30), (?, 0, 90)", eventId, eventId, eventId, eventId, eventId);
        jdbcTemplate.update("INSERT INTO event_schedule (event_id, session_mode) VALUES (?, 'TIMED')", eventId);
        long dateId = insert("INSERT INTO event_date (event_id, calendar_date) VALUES (?, '2027-03-14') RETURNING id", eventId);
        jdbcTemplate.update("INSERT INTO event_session (event_id, date_id, start_time, end_time, price_adjustment_kind) "
                + "VALUES (?, ?, '19:00', '21:00', 'NONE')", eventId, dateId);
        return eventId;
    }

    private long insert(String sql, Object... values) {
        Long id = jdbcTemplate.queryForObject(sql, Long.class, values);
        assertThat(id).isNotNull();
        return id;
    }
}
