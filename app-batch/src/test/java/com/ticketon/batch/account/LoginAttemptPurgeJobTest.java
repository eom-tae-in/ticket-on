package com.ticketon.batch.account;

import static org.assertj.core.api.Assertions.assertThat;

import com.ticketon.common.KoreanTime;
import com.ticketon.common.MutableClock;
import java.time.LocalDateTime;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.scheduling.config.ScheduledTaskRegistrar;
import org.springframework.scheduling.support.SimpleTriggerContext;

@DisplayName("오래된 로그인 시도 기록 삭제 작업")
class LoginAttemptPurgeJobTest {

    private final AtomicInteger runs = new AtomicInteger();
    private final LoginAttemptPurgeJob job = new LoginAttemptPurgeJob(runs::incrementAndGet);

    @Test
    @DisplayName("매일 오전 4시(한국 시각)에 깨우고, 깨우면 유스케이스를 한 번 부른다")
    void runsEveryDayAtFourInKorea() {
        ScheduledTaskRegistrar registrar = new ScheduledTaskRegistrar();

        job.configureTasks(registrar);
        registrar.getTriggerTaskList().getFirst().getRunnable().run();

        assertThat(runs).hasValue(1);
        MutableClock beforeFour = MutableClock.at(LocalDateTime.of(2026, 10, 16, 3, 59));
        assertThat(LoginAttemptPurgeJob.trigger().nextExecution(new SimpleTriggerContext(beforeFour)))
                .isEqualTo(KoreanTime.toInstant(LocalDateTime.of(2026, 10, 16, 4, 0)));
    }
}
