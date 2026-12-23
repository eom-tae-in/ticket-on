package com.ticketon.batch.booking;

import com.ticketon.application.booking.port.in.ExpireSeatHoldsResult;
import com.ticketon.application.booking.port.in.ExpireSeatHoldsUseCase;
import com.ticketon.common.KoreanTime;
import com.ticketon.domain.policy.ProposedPolicy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.SchedulingConfigurer;
import org.springframework.scheduling.config.ScheduledTaskRegistrar;
import org.springframework.scheduling.support.CronTrigger;
import org.springframework.stereotype.Component;

/**
 * 선점 만료 정리 작업 — {@link ProposedPolicy#SEAT_HOLD_EXPIRY_INTERVAL_MINUTES}분마다 0초에 {@link ExpireSeatHoldsUseCase}를 부른다(docs/06
 * "표시와 만료"). 들어오는 어댑터라 부르기만 한다. 앞 작업이 길어지면 다음 작업은 그 뒤에 돈다. 정리한 선점이 없으면 기록하지 않는다.
 */
@Component
public class SeatHoldExpiryJob implements SchedulingConfigurer {

    private static final Logger log = LoggerFactory.getLogger(SeatHoldExpiryJob.class);

    private final ExpireSeatHoldsUseCase expireSeatHoldsUseCase;

    public SeatHoldExpiryJob(ExpireSeatHoldsUseCase expireSeatHoldsUseCase) {
        this.expireSeatHoldsUseCase = expireSeatHoldsUseCase;
    }

    @Override
    public void configureTasks(ScheduledTaskRegistrar registrar) {
        registrar.addTriggerTask(this::run, trigger());
    }

    static CronTrigger trigger() {
        return new CronTrigger("0 */%d * * * *".formatted(ProposedPolicy.SEAT_HOLD_EXPIRY_INTERVAL_MINUTES), KoreanTime.ZONE);
    }

    /** 시간이 끝난 선점을 한 번 정리한다. */
    public void run() {
        ExpireSeatHoldsResult result = expireSeatHoldsUseCase.expire();
        if (result.expiredCount() > 0) {
            log.info("시간이 끝난 선점 정리: {}건", result.expiredCount());
        }
    }
}
