package com.ticketon.batch.account;

import static org.assertj.core.api.Assertions.assertThat;

import com.ticketon.batch.TicketOnBatchApplication;
import com.ticketon.common.KoreanTime;
import com.ticketon.common.MutableClock;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.convention.TestBean;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** 마케팅 수신 동의 2년 재확인 작업(#133). Docker가 없는 환경에서는 건너뛴다. */
@SpringBootTest(classes = TicketOnBatchApplication.class, webEnvironment = WebEnvironment.NONE,
        properties = {"spring.flyway.enabled=true", "ticketon.batch.scheduling.enabled=false"})
@Testcontainers(disabledWithoutDocker = true)
@DisplayName("마케팅 수신 동의 2년 재확인 작업 (진짜 PostgreSQL)")
class MarketingReconfirmationJobIntegrationTest {

    private static final LocalDateTime AGREED = LocalDateTime.of(2026, 3, 1, 21, 0);

    private static final MutableClock MUTABLE_CLOCK = MutableClock.at(AGREED);

    @Container
    @ServiceConnection
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    @TestBean(name = "clock")
    private Clock clock;

    @Autowired
    private MarketingReconfirmationJob job;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    static Clock clock() {
        return MUTABLE_CLOCK;
    }

    @Test
    @DisplayName("동의한 지 2년이 된 날 한 통만 보내고 동의는 이어진다. 그날부터 다시 2년 뒤에 또 보낸다")
    void notifiesEveryTwoYears() {
        store("haneul@example.com", "ACTIVE", true);
        store("suspended@example.com", "SUSPENDED", true);
        jdbcTemplate.update("""
                INSERT INTO audience_suspension (audience_account_id, reason, suspended_at)
                SELECT id, '허위 신고', now() FROM audience_account WHERE status = 'SUSPENDED'""");
        store("never@example.com", "ACTIVE", false);

        MUTABLE_CLOCK.moveTo(LocalDateTime.of(2028, 2, 29, 10, 0));
        job.run();
        assertThat(notified()).isEmpty();

        MUTABLE_CLOCK.moveTo(LocalDateTime.of(2028, 3, 1, 10, 0));
        job.run();
        job.run();
        MUTABLE_CLOCK.moveTo(LocalDateTime.of(2028, 3, 2, 10, 0));
        job.run();
        assertThat(notified()).containsExactly("haneul@example.com", "suspended@example.com");
        assertThat(jdbcTemplate.queryForObject("SELECT body FROM audience_notification_inbox WHERE kind = 'MARKETING_CONSENT_RECONFIRMED' ORDER BY id LIMIT 1",
                String.class)).contains("2026-03-01에", "그만 받으려면 여기를 눌러 주세요: http://localhost:3000/unsubscribe/", "ticket-on · contact@example.com");
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM audience_consent_record", Long.class)).isEqualTo(3);

        MUTABLE_CLOCK.moveTo(LocalDateTime.of(2030, 3, 1, 10, 0));
        job.run();
        assertThat(notified()).hasSize(4);
    }

    private List<String> notified() {
        return jdbcTemplate.queryForList("SELECT recipient_address FROM notification_send_record WHERE kind = 'MARKETING_CONSENT_RECONFIRMED' ORDER BY id",
                String.class);
    }

    private void store(String email, String status, boolean agreed) {
        Timestamp agreedAt = Timestamp.from(KoreanTime.toInstant(AGREED));
        jdbcTemplate.update("""
                WITH account AS (
                    INSERT INTO audience_account (status, name, birth_date, email, email_lowercase, phone_number, password_hash, signed_up_at,
                        email_verified_at)
                    VALUES (?, '김하늘', '1999-05-01', ?, ?, ?, '{test}hashed-password', ?, ?) RETURNING id)
                INSERT INTO audience_consent_record (audience_account_id, item, agreed, recorded_at)
                SELECT id, 'MARKETING', ?, ? FROM account""", status, email, email, "0101234%04d".formatted(email.length()), agreedAt, agreedAt, agreed,
                agreedAt);
    }
}
