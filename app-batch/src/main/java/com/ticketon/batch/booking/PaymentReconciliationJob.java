package com.ticketon.batch.booking;

import com.ticketon.application.booking.port.in.ReconcilePaymentsResult;
import com.ticketon.application.booking.port.in.ReconcilePaymentsUseCase;
import com.ticketon.common.KoreanTime;
import com.ticketon.domain.policy.ProposedPolicy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.SchedulingConfigurer;
import org.springframework.scheduling.config.ScheduledTaskRegistrar;
import org.springframework.scheduling.support.CronTrigger;
import org.springframework.stereotype.Component;

/**
 * 결과를 모르는 결제를 맞추는 작업 — {@link ProposedPolicy#PAYMENT_RECONCILIATION_INTERVAL_MINUTES}분마다 30초에 {@link ReconcilePaymentsUseCase}를
 * 부른다(docs/06 "응답이 안 오는 결제"). 매 분 0초에 도는 다른 작업과 겹치지 않게 30초에 돈다. 맞춘 결제가 없으면 기록하지 않는다.
 */
@Component
public class PaymentReconciliationJob implements SchedulingConfigurer {

    private static final Logger log = LoggerFactory.getLogger(PaymentReconciliationJob.class);

    private final ReconcilePaymentsUseCase reconcilePaymentsUseCase;

    public PaymentReconciliationJob(ReconcilePaymentsUseCase reconcilePaymentsUseCase) {
        this.reconcilePaymentsUseCase = reconcilePaymentsUseCase;
    }

    @Override
    public void configureTasks(ScheduledTaskRegistrar registrar) {
        registrar.addTriggerTask(this::run, trigger());
    }

    static CronTrigger trigger() {
        return new CronTrigger("30 */%d * * * *".formatted(ProposedPolicy.PAYMENT_RECONCILIATION_INTERVAL_MINUTES), KoreanTime.ZONE);
    }

    /** 결과를 모르는 결제를 한 번 맞춘다. */
    public void run() {
        ReconcilePaymentsResult result = reconcilePaymentsUseCase.reconcileAll();
        if (result.settledCount() > 0 || result.waitingCount() > 0) {
            log.info("결과를 모르는 결제 맞추기: 정해짐 {}건, 아직 모름 {}건", result.settledCount(), result.waitingCount());
        }
    }
}
