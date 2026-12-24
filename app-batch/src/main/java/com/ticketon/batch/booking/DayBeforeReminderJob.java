package com.ticketon.batch.booking;

import com.ticketon.application.booking.port.in.SendDayBeforeRemindersUseCase;
import com.ticketon.common.KoreanTime;
import com.ticketon.domain.policy.TimePolicy;
import java.time.LocalTime;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.SchedulingConfigurer;
import org.springframework.scheduling.config.ScheduledTaskRegistrar;
import org.springframework.scheduling.support.CronTrigger;
import org.springframework.stereotype.Component;

/** 공연 전날 리마인더 작업 — 매일 {@link TimePolicy#DAY_BEFORE_REMINDER_TIME}(한국 시각)에 {@link SendDayBeforeRemindersUseCase}를 부른다. */
@Component
public class DayBeforeReminderJob implements SchedulingConfigurer {

    private static final Logger log = LoggerFactory.getLogger(DayBeforeReminderJob.class);

    private final SendDayBeforeRemindersUseCase sendDayBeforeRemindersUseCase;

    public DayBeforeReminderJob(SendDayBeforeRemindersUseCase sendDayBeforeRemindersUseCase) {
        this.sendDayBeforeRemindersUseCase = sendDayBeforeRemindersUseCase;
    }

    @Override
    public void configureTasks(ScheduledTaskRegistrar registrar) {
        registrar.addTriggerTask(this::run, trigger());
    }

    static CronTrigger trigger() {
        LocalTime runTime = TimePolicy.DAY_BEFORE_REMINDER_TIME;
        return new CronTrigger("%d %d %d * * *".formatted(runTime.getSecond(), runTime.getMinute(), runTime.getHour()), KoreanTime.ZONE);
    }

    /** 내일 회차의 리마인더를 한 번 보낸다. */
    public void run() {
        log.info("공연 전날 리마인더: {}건", sendDayBeforeRemindersUseCase.sendForTomorrow());
    }
}
