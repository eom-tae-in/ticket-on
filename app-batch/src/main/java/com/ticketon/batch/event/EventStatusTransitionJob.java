package com.ticketon.batch.event;

import com.ticketon.application.event.port.in.AdvanceEventStatusesResult;
import com.ticketon.application.event.port.in.AdvanceEventStatusesUseCase;
import com.ticketon.common.KoreanTime;
import com.ticketon.domain.policy.ProposedPolicy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.SchedulingConfigurer;
import org.springframework.scheduling.config.ScheduledTaskRegistrar;
import org.springframework.scheduling.support.CronTrigger;
import org.springframework.stereotype.Component;

/**
 * 행사 상태 자동 전환 작업 — {@link ProposedPolicy#EVENT_STATUS_TRANSITION_INTERVAL_MINUTES}분마다 0초에 {@link AdvanceEventStatusesUseCase}를
 * 부른다(docs/04 "전환 트리거"). 들어오는 어댑터라 부르기만 한다. 앞 작업이 길어지면 다음 작업은 그 뒤에 돈다. 바뀐 행사가 없으면 기록하지 않는다 — 매
 * 분 같은 줄이 쌓인다.
 */
@Component
public class EventStatusTransitionJob implements SchedulingConfigurer {

    private static final Logger log = LoggerFactory.getLogger(EventStatusTransitionJob.class);

    private final AdvanceEventStatusesUseCase advanceEventStatusesUseCase;

    public EventStatusTransitionJob(AdvanceEventStatusesUseCase advanceEventStatusesUseCase) {
        this.advanceEventStatusesUseCase = advanceEventStatusesUseCase;
    }

    @Override
    public void configureTasks(ScheduledTaskRegistrar registrar) {
        registrar.addTriggerTask(this::run, trigger());
    }

    static CronTrigger trigger() {
        return new CronTrigger("0 */%d * * * *".formatted(ProposedPolicy.EVENT_STATUS_TRANSITION_INTERVAL_MINUTES), KoreanTime.ZONE);
    }

    /** 상태 자동 전환을 한 번 돌린다. */
    public void run() {
        AdvanceEventStatusesResult result = advanceEventStatusesUseCase.advance();
        if (!result.advancedEventIds().isEmpty()) {
            log.info("행사 상태 자동 전환: 행사 {}건 {}", result.advancedEventIds().size(), result.advancedEventIds());
        }
    }
}
