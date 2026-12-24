package com.ticketon.batch.account;

import com.ticketon.application.account.port.in.SendWaitingMarketingMailsUseCase;
import com.ticketon.common.KoreanTime;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.SchedulingConfigurer;
import org.springframework.scheduling.config.ScheduledTaskRegistrar;
import org.springframework.scheduling.support.CronTrigger;
import org.springframework.stereotype.Component;

/** 관리자가 보내기로 한 광고 메일을 1분마다 나눠 보낸다({@link SendWaitingMarketingMailsUseCase}). 보낸 것이 없으면 기록하지 않는다. */
@Component
public class MarketingMailJob implements SchedulingConfigurer {

    private static final Logger log = LoggerFactory.getLogger(MarketingMailJob.class);

    private final SendWaitingMarketingMailsUseCase sendWaitingMarketingMailsUseCase;

    public MarketingMailJob(SendWaitingMarketingMailsUseCase sendWaitingMarketingMailsUseCase) {
        this.sendWaitingMarketingMailsUseCase = sendWaitingMarketingMailsUseCase;
    }

    @Override
    public void configureTasks(ScheduledTaskRegistrar registrar) {
        registrar.addTriggerTask(this::run, new CronTrigger("30 * * * * *", KoreanTime.ZONE));
    }

    public void run() {
        int sent = sendWaitingMarketingMailsUseCase.sendWaiting();
        if (sent > 0) {
            log.info("광고 메일 {}통을 보냈습니다", sent);
        }
    }
}
