package com.ticketon.batch.account;

import com.ticketon.application.account.port.in.PurgeLoginAttemptsUseCase;
import com.ticketon.common.KoreanTime;
import com.ticketon.domain.policy.TimePolicy;
import java.time.LocalTime;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.SchedulingConfigurer;
import org.springframework.scheduling.config.ScheduledTaskRegistrar;
import org.springframework.scheduling.support.CronTrigger;
import org.springframework.stereotype.Component;

/**
 * 오래된 로그인 시도 기록 삭제 작업 — 매일 {@link TimePolicy#EXPIRED_RECORD_PURGE_RUN_TIME}(한국 시각)에
 * {@link PurgeLoginAttemptsUseCase}를 부른다(docs/99 C "로그인 시도 제한").
 * <p>
 * 들어오는 어댑터라 유스케이스를 부르기만 한다. 실패하면 스케줄러가 오류 기록을 남기고 다음 날 다시 돈다.
 */
@Component
public class LoginAttemptPurgeJob implements SchedulingConfigurer {

    private static final Logger log = LoggerFactory.getLogger(LoginAttemptPurgeJob.class);

    private final PurgeLoginAttemptsUseCase purgeLoginAttemptsUseCase;

    public LoginAttemptPurgeJob(PurgeLoginAttemptsUseCase purgeLoginAttemptsUseCase) {
        this.purgeLoginAttemptsUseCase = purgeLoginAttemptsUseCase;
    }

    @Override
    public void configureTasks(ScheduledTaskRegistrar registrar) {
        registrar.addTriggerTask(this::run, trigger());
    }

    /** 매일 그 시각(한국 시각)에 깨우는 시각표. */
    static CronTrigger trigger() {
        LocalTime runTime = TimePolicy.EXPIRED_RECORD_PURGE_RUN_TIME;
        String everyDay = "%d %d %d * * *".formatted(runTime.getSecond(), runTime.getMinute(), runTime.getHour());
        return new CronTrigger(everyDay, KoreanTime.ZONE);
    }

    /** 오래된 로그인 시도 기록 삭제를 한 번 돌린다. */
    public void run() {
        log.info("오래된 로그인 시도 기록 삭제: {}건", purgeLoginAttemptsUseCase.purgeLoginAttempts());
    }
}
