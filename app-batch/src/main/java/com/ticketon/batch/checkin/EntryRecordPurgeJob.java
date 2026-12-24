package com.ticketon.batch.checkin;

import com.ticketon.application.checkin.port.in.PurgeExpiredEntryRecordsUseCase;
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

/**
 * 입장 기록 삭제 작업 — 매일 {@link TimePolicy#EXPIRED_RECORD_PURGE_RUN_TIME}(한국 시각)에 돈다(docs/10 "검표 기록 보관"). 하루 빠져도 다음 작업이 밀린
 * 행사를 지운다.
 */
@Component
public class EntryRecordPurgeJob implements SchedulingConfigurer {

    private static final Logger log = LoggerFactory.getLogger(EntryRecordPurgeJob.class);

    private final PurgeExpiredEntryRecordsUseCase purgeExpiredEntryRecordsUseCase;

    public EntryRecordPurgeJob(PurgeExpiredEntryRecordsUseCase purgeExpiredEntryRecordsUseCase) {
        this.purgeExpiredEntryRecordsUseCase = purgeExpiredEntryRecordsUseCase;
    }

    @Override
    public void configureTasks(ScheduledTaskRegistrar registrar) {
        registrar.addTriggerTask(this::run, trigger());
    }

    /** 매일 그 시각(한국 시각)에 깨우는 시각표. */
    static CronTrigger trigger() {
        LocalTime runTime = TimePolicy.EXPIRED_RECORD_PURGE_RUN_TIME;
        return new CronTrigger("%d %d %d * * *".formatted(runTime.getSecond(), runTime.getMinute(), runTime.getHour()), KoreanTime.ZONE);
    }

    public void run() {
        List<Long> purgedEventIds = purgeExpiredEntryRecordsUseCase.purgeExpiredEntryRecords();
        log.info("보관 기간이 지난 입장 기록 삭제: 행사 {}건 {}", purgedEventIds.size(), purgedEventIds);
    }
}
