package com.ticketon.persistence.account;

import static com.ticketon.persistence.jooq.Tables.LOGIN_ATTEMPT;
import static org.assertj.core.api.Assertions.assertThat;

import com.ticketon.common.KoreanTime;
import com.ticketon.domain.account.AccountKind;
import com.ticketon.domain.account.ClientAddress;
import com.ticketon.domain.account.EmailAddress;
import com.ticketon.domain.account.LoginAttemptKey;
import com.ticketon.domain.account.LoginAttempts;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.flywaydb.core.Flyway;
import org.jooq.CloseableDSLContext;
import org.jooq.impl.DSL;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * 진짜 PostgreSQL에 로그인 시도 기록(V32)을 저장한다. Docker가 없는 환경에서는 건너뛴다.
 */
@Testcontainers(disabledWithoutDocker = true)
@DisplayName("로그인 시도 기록 저장소 (진짜 PostgreSQL)")
class LoginAttemptPersistenceAdapterTest {

    private static final Instant NOW = KoreanTime.toInstant(LocalDateTime.of(2026, 10, 15, 10, 0));

    private static final LoginAttemptKey SEOYUN = key("seoyun@example.com", "203.0.113.7");

    @Container
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    private static CloseableDSLContext dsl;

    private LoginAttemptPersistenceAdapter adapter;

    @BeforeAll
    static void migrate() {
        Flyway.configure()
                .dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
                .load()
                .migrate();
        dsl = connect();
    }

    @AfterAll
    static void close() {
        dsl.close();
    }

    @BeforeEach
    void prepare() {
        dsl.truncate(LOGIN_ATTEMPT).execute();
        adapter = new LoginAttemptPersistenceAdapter(dsl);
    }

    @Test
    @DisplayName("처음이면 실패 0번이고, 저장한 횟수와 일시를 다시 읽는다. 이메일은 대소문자를 가리지 않고 원문을 남기지 않는다")
    void savesAndReadsAttempts() {
        assertThat(adapter.lock(SEOYUN, NOW).failureCount()).isZero();

        adapter.save(new LoginAttempts(SEOYUN, 3, NOW.plusSeconds(5)));

        LoginAttemptKey uppercase = key("SEOYUN@Example.com", "203.0.113.7");
        assertThat(adapter.lock(uppercase, NOW.plusSeconds(60)))
                .isEqualTo(new LoginAttempts(uppercase, 3, NOW.plusSeconds(5)));
        assertThat(dsl.fetchValue("SELECT login_attempt::text FROM login_attempt").toString()).doesNotContain("seoyun");
    }

    @Test
    @DisplayName("로그인에 성공하면 그 주소의 기록만, 비밀번호를 재설정하면 그 계정의 모든 주소의 기록을 지운다")
    void deletesByAddressOrAccount() {
        LoginAttemptKey venueWifi = key("seoyun@example.com", "198.51.100.20");
        LoginAttemptKey staff = new LoginAttemptKey(AccountKind.STAFF, SEOYUN.email(), SEOYUN.clientAddress());
        List.of(SEOYUN, venueWifi, staff).forEach(key -> adapter.save(adapter.lock(key, NOW).attempt(NOW)));

        adapter.delete(SEOYUN);
        assertThat(adapter.lock(SEOYUN, NOW).failureCount()).isZero();
        assertThat(adapter.lock(venueWifi, NOW).failureCount()).isEqualTo(1);

        adapter.deleteAllOf(AccountKind.AUDIENCE, EmailAddress.of("Seoyun@example.com"));
        assertThat(adapter.lock(venueWifi, NOW).failureCount()).isZero();
        assertThat(adapter.lock(staff, NOW).failureCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("마지막 시도가 그 일시보다 앞선 기록만 지운다")
    void deletesOldAttempts() {
        adapter.lock(SEOYUN, NOW);
        adapter.lock(key("dohyun@example.com", "203.0.113.7"), NOW.plusSeconds(1));

        assertThat(adapter.deleteAttemptedBefore(NOW.plusSeconds(1))).isEqualTo(1);
        assertThat(dsl.fetchCount(LOGIN_ATTEMPT)).isEqualTo(1);
    }

    @Test
    @DisplayName("같은 계정에 같은 주소로 한꺼번에 8번 시도해도 빠짐없이 센다")
    void countsConcurrentAttempts() throws Exception {
        int attempts = 8;
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(attempts);
        try {
            List<Future<?>> results = new ArrayList<>();
            for (int index = 0; index < attempts; index++) {
                results.add(executor.submit(() -> {
                    try (CloseableDSLContext connection = connect()) {
                        start.await();
                        connection.transaction(transaction -> {
                            LoginAttemptPersistenceAdapter own = new LoginAttemptPersistenceAdapter(transaction.dsl());
                            own.save(own.lock(SEOYUN, NOW).attempt(NOW));
                        });
                    }
                    return null;
                }));
            }
            start.countDown();
            for (Future<?> result : results) {
                result.get(60, TimeUnit.SECONDS);
            }
        } finally {
            executor.shutdownNow();
        }

        assertThat(adapter.lock(SEOYUN, NOW).failureCount()).isEqualTo(attempts);
    }

    private static CloseableDSLContext connect() {
        return DSL.using(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
    }

    private static LoginAttemptKey key(String email, String address) {
        return new LoginAttemptKey(AccountKind.AUDIENCE, EmailAddress.of(email), ClientAddress.of(address));
    }
}
