package com.ticketon.batch.booking;

import com.ticketon.application.booking.port.in.SeparateExpiredBookersUseCase;
import com.ticketon.common.KoreanTime;
import com.ticketon.domain.policy.TimePolicy;
import java.time.LocalTime;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.SchedulingConfigurer;
import org.springframework.scheduling.config.ScheduledTaskRegistrar;
import org.springframework.scheduling.support.CronTrigger;
import org.springframework.stereotype.Component;

/** 5년 지난 예매에서 누가 샀는지 지우기 — 매일 오전 4시(보관 기간이 지난 기록 삭제와 같은 때). */
@Component
public class BookerSeparationJob implements SchedulingConfigurer {

    private static final Logger log = LoggerFactory.getLogger(BookerSeparationJob.class);

    private final SeparateExpiredBookersUseCase separateExpiredBookersUseCase;

    public BookerSeparationJob(SeparateExpiredBookersUseCase separateExpiredBookersUseCase) {
        this.separateExpiredBookersUseCase = separateExpiredBookersUseCase;
    }

    @Override
    public void configureTasks(ScheduledTaskRegistrar registrar) {
        registrar.addTriggerTask(this::run, trigger());
    }

    static CronTrigger trigger() {
        LocalTime runTime = TimePolicy.EXPIRED_RECORD_PURGE_RUN_TIME;
        return new CronTrigger("%d %d %d * * *".formatted(runTime.getSecond(), runTime.getMinute(), runTime.getHour()), KoreanTime.ZONE);
    }

    public void run() {
        List<Long> separated = separateExpiredBookersUseCase.separateExpiredBookers();
        log.info("5년 지난 예매의 관객 연결 끊기: 행사 {}건 {}", separated.size(), separated);
    }
}
