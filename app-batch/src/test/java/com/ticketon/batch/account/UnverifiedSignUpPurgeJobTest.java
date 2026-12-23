package com.ticketon.batch.account;

import static org.assertj.core.api.Assertions.assertThat;

import com.ticketon.application.account.port.in.PurgeUnverifiedSignUpsResult;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.scheduling.config.IntervalTask;
import org.springframework.scheduling.config.ScheduledTaskRegistrar;

@DisplayName("제때 인증하지 않은 가입 삭제 작업")
class UnverifiedSignUpPurgeJobTest {

    private final AtomicInteger runs = new AtomicInteger();
    private final UnverifiedSignUpPurgeJob job = new UnverifiedSignUpPurgeJob(() -> {
        runs.incrementAndGet();
        return new PurgeUnverifiedSignUpsResult(2, 1);
    });

    @Test
    @DisplayName("10분마다 깨우고, 깨우면 유스케이스를 한 번 부른다")
    void runsEveryTenMinutes() {
        ScheduledTaskRegistrar registrar = new ScheduledTaskRegistrar();

        job.configureTasks(registrar);
        IntervalTask task = registrar.getFixedDelayTaskList().getFirst();
        task.getRunnable().run();

        assertThat(task.getIntervalDuration()).isEqualTo(Duration.ofMinutes(10));
        assertThat(runs).hasValue(1);
    }
}
