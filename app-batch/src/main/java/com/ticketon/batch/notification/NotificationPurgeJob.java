package com.ticketon.batch.notification;

import com.ticketon.application.notification.port.in.PurgeExpiredNotificationsResult;
import com.ticketon.application.notification.port.in.PurgeExpiredNotificationsUseCase;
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
 * 보관 기간이 지난 알림함 · 발송 이력 삭제 작업 — 매일 {@link TimePolicy#EXPIRED_RECORD_PURGE_RUN_TIME}(한국 시각)에
 * {@link PurgeExpiredNotificationsUseCase}를 부른다(docs/11 "데이터 보관" — 알림함 1년, 발송 이력 90일).
 * <p>
 * 들어오는 어댑터라 유스케이스를 부르기만 한다. 실패하면 스케줄러가 오류 기록을 남기고 다음 날 다시 돈다.
 */
@Component
public class NotificationPurgeJob implements SchedulingConfigurer {

    private static final Logger log = LoggerFactory.getLogger(NotificationPurgeJob.class);

    private final PurgeExpiredNotificationsUseCase purgeExpiredNotificationsUseCase;

    public NotificationPurgeJob(PurgeExpiredNotificationsUseCase purgeExpiredNotificationsUseCase) {
        this.purgeExpiredNotificationsUseCase = purgeExpiredNotificationsUseCase;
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

    /** 보관 기간이 지난 알림 기록 삭제를 한 번 돌린다. */
    public void run() {
        PurgeExpiredNotificationsResult result = purgeExpiredNotificationsUseCase.purgeExpiredNotifications();
        log.info("보관 기간이 지난 알림 기록 삭제: 알림함 {}건, 발송 이력 {}건", result.inboxCount(), result.sendRecordCount());
    }
}
