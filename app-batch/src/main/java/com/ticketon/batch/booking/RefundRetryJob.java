package com.ticketon.batch.booking;

import com.ticketon.application.booking.port.in.SendDueRefundsUseCase;
import com.ticketon.common.KoreanTime;
import com.ticketon.domain.policy.ProposedPolicy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.SchedulingConfigurer;
import org.springframework.scheduling.config.ScheduledTaskRegistrar;
import org.springframework.scheduling.support.CronTrigger;
import org.springframework.stereotype.Component;

/**
 * 끝나지 않은 환불을 다시 요청하는 작업 — {@link ProposedPolicy#REFUND_RETRY_INTERVAL_MINUTES}분마다 45초에 {@link SendDueRefundsUseCase}를
 * 부른다(docs/99 E "취소 · 환불"). 끝난 환불이 없으면 기록하지 않는다.
 */
@Component
public class RefundRetryJob implements SchedulingConfigurer {

    private static final Logger log = LoggerFactory.getLogger(RefundRetryJob.class);

    private final SendDueRefundsUseCase sendDueRefundsUseCase;

    public RefundRetryJob(SendDueRefundsUseCase sendDueRefundsUseCase) {
        this.sendDueRefundsUseCase = sendDueRefundsUseCase;
    }

    @Override
    public void configureTasks(ScheduledTaskRegistrar registrar) {
        registrar.addTriggerTask(this::run, trigger());
    }

    static CronTrigger trigger() {
        return new CronTrigger("45 */%d * * * *".formatted(ProposedPolicy.REFUND_RETRY_INTERVAL_MINUTES), KoreanTime.ZONE);
    }

    /** 다시 요청할 때가 된 환불을 한 번 보낸다. */
    public void run() {
        int completed = sendDueRefundsUseCase.sendDue();
        if (completed > 0) {
            log.info("미뤄진 환불 {}건을 끝냈습니다", completed);
        }
    }
}
