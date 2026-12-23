package com.ticketon.batch.account;

import com.ticketon.application.account.port.in.PurgeUnverifiedSignUpsResult;
import com.ticketon.application.account.port.in.PurgeUnverifiedSignUpsUseCase;
import com.ticketon.domain.policy.TimePolicy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.SchedulingConfigurer;
import org.springframework.scheduling.config.ScheduledTaskRegistrar;
import org.springframework.stereotype.Component;

/**
 * 제때 인증하지 않은 가입 삭제 작업 — {@link TimePolicy#UNVERIFIED_SIGN_UP_PURGE_INTERVAL}마다 {@link PurgeUnverifiedSignUpsUseCase}를
 * 부른다(docs/01 "인증 메일을 못 받았을 때"). 하루 한 번이 아니라 자주 도는 까닭은, 다시 가입하려는 사람이 이메일과 번호가 풀리기를 오래 기다리지
 * 않게 하기 위해서다.
 * <p>
 * 들어오는 어댑터라 유스케이스를 부르기만 한다. 실패하면 스케줄러가 오류 기록을 남기고 다음 차례에 다시 돈다.
 */
@Component
public class UnverifiedSignUpPurgeJob implements SchedulingConfigurer {

    private static final Logger log = LoggerFactory.getLogger(UnverifiedSignUpPurgeJob.class);

    private final PurgeUnverifiedSignUpsUseCase purgeUnverifiedSignUpsUseCase;

    public UnverifiedSignUpPurgeJob(PurgeUnverifiedSignUpsUseCase purgeUnverifiedSignUpsUseCase) {
        this.purgeUnverifiedSignUpsUseCase = purgeUnverifiedSignUpsUseCase;
    }

    @Override
    public void configureTasks(ScheduledTaskRegistrar registrar) {
        registrar.addFixedDelayTask(this::run, TimePolicy.UNVERIFIED_SIGN_UP_PURGE_INTERVAL);
    }

    /** 제때 인증하지 않은 가입 삭제를 한 번 돌린다. 지운 것이 있을 때만 기록한다. */
    public void run() {
        PurgeUnverifiedSignUpsResult result = purgeUnverifiedSignUpsUseCase.purgeUnverifiedSignUps();
        if (result.audienceCount() + result.staffCount() > 0) {
            log.info("제때 인증하지 않은 가입 삭제: 관객 {}건, 운영진 {}건", result.audienceCount(), result.staffCount());
        }
    }
}
