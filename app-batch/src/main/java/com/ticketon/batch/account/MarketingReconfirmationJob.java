package com.ticketon.batch.account;

import com.ticketon.application.account.port.in.ReconfirmMarketingConsentUseCase;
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
 * 마케팅 수신 동의 2년 재확인 작업 — 매일 {@link TimePolicy#MARKETING_RECONFIRMATION_RUN_TIME}(한국 시각)에
 * {@link ReconfirmMarketingConsentUseCase}를 부른다(docs/12 "마케팅 발송"). 하루 빠져도 다음 날 밀린 사람까지 안내한다.
 */
@Component
public class MarketingReconfirmationJob implements SchedulingConfigurer {

    private static final Logger log = LoggerFactory.getLogger(MarketingReconfirmationJob.class);

    private final ReconfirmMarketingConsentUseCase reconfirmMarketingConsentUseCase;

    public MarketingReconfirmationJob(ReconfirmMarketingConsentUseCase reconfirmMarketingConsentUseCase) {
        this.reconfirmMarketingConsentUseCase = reconfirmMarketingConsentUseCase;
    }

    @Override
    public void configureTasks(ScheduledTaskRegistrar registrar) {
        registrar.addTriggerTask(this::run, trigger());
    }

    static CronTrigger trigger() {
        LocalTime runTime = TimePolicy.MARKETING_RECONFIRMATION_RUN_TIME;
        return new CronTrigger("%d %d %d * * *".formatted(runTime.getSecond(), runTime.getMinute(), runTime.getHour()), KoreanTime.ZONE);
    }

    public void run() {
        log.info("마케팅 수신 동의 재확인: {}명", reconfirmMarketingConsentUseCase.notifyDue());
    }
}
