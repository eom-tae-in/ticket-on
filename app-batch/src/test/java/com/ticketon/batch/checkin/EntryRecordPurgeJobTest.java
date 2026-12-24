package com.ticketon.batch.checkin;

import static org.assertj.core.api.Assertions.assertThat;

import com.ticketon.common.KoreanTime;
import com.ticketon.common.MutableClock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.scheduling.config.ScheduledTaskRegistrar;
import org.springframework.scheduling.support.SimpleTriggerContext;

@DisplayName("보관 기간이 지난 입장 기록 삭제 작업")
class EntryRecordPurgeJobTest {

    private final AtomicInteger runs = new AtomicInteger();
    private final EntryRecordPurgeJob job = new EntryRecordPurgeJob(() -> {
        runs.incrementAndGet();
        return List.of(7L);
    });

    @Test
    @DisplayName("매일 오전 4시(한국 시각)에 깨우고, 깨우면 유스케이스를 한 번 부른다")
    void runsEveryDayAtFourInKorea() {
        ScheduledTaskRegistrar registrar = new ScheduledTaskRegistrar();

        job.configureTasks(registrar);
        registrar.getTriggerTaskList().getFirst().getRunnable().run();

        assertThat(runs).hasValue(1);
        assertThat(EntryRecordPurgeJob.trigger().nextExecution(new SimpleTriggerContext(MutableClock.at(LocalDateTime.of(2027, 10, 16, 3, 59)))))
                .isEqualTo(KoreanTime.toInstant(LocalDateTime.of(2027, 10, 16, 4, 0)));
    }
}
