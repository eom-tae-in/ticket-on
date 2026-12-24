package com.ticketon.batch.event;

import com.ticketon.application.event.port.in.SendDueOpenAlertsUseCase;
import com.ticketon.common.KoreanTime;
import com.ticketon.domain.policy.ProposedPolicy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.SchedulingConfigurer;
import org.springframework.scheduling.config.ScheduledTaskRegistrar;
import org.springframework.scheduling.support.CronTrigger;
import org.springframework.stereotype.Component;

/**
 * 오픈 알림 발송 작업 — 행사 상태 자동 전환({@link EventStatusTransitionJob}) {@link ProposedPolicy#OPEN_ALERT_DELAY_SECONDS}초 뒤에
 * {@link SendDueOpenAlertsUseCase}를 부른다. 막 열린 행사의 신청자가 같은 분에 받는다.
 */
@Component
public class OpenAlertJob implements SchedulingConfigurer {

    private static final Logger log = LoggerFactory.getLogger(OpenAlertJob.class);

    private final SendDueOpenAlertsUseCase sendDueOpenAlertsUseCase;

    public OpenAlertJob(SendDueOpenAlertsUseCase sendDueOpenAlertsUseCase) {
        this.sendDueOpenAlertsUseCase = sendDueOpenAlertsUseCase;
    }

    @Override
    public void configureTasks(ScheduledTaskRegistrar registrar) {
        registrar.addTriggerTask(this::run, trigger());
    }

    static CronTrigger trigger() {
        return new CronTrigger("%d */%d * * * *".formatted(ProposedPolicy.OPEN_ALERT_DELAY_SECONDS,
                ProposedPolicy.EVENT_STATUS_TRANSITION_INTERVAL_MINUTES), KoreanTime.ZONE);
    }

    /** 오픈 알림을 한 번 보낸다. */
    public void run() {
        int sent = sendDueOpenAlertsUseCase.sendDue();
        if (sent > 0) {
            log.info("오픈 알림: {}건", sent);
        }
    }
}
