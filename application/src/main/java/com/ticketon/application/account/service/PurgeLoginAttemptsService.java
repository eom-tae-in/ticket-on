package com.ticketon.application.account.service;

import com.ticketon.application.account.port.in.PurgeLoginAttemptsUseCase;
import com.ticketon.application.account.port.out.LoginAttemptRepository;
import com.ticketon.domain.policy.TimePolicy;
import java.time.Clock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 오래된 로그인 시도 기록 지우기 — 마지막 시도에서 {@link TimePolicy#LOGIN_ATTEMPT_RETENTION}이 지난 기록을 지운다. */
@Service
public class PurgeLoginAttemptsService implements PurgeLoginAttemptsUseCase {

    private final LoginAttemptRepository attemptRepository;
    private final Clock clock;

    public PurgeLoginAttemptsService(LoginAttemptRepository attemptRepository, Clock clock) {
        this.attemptRepository = attemptRepository;
        this.clock = clock;
    }

    @Override
    @Transactional
    public int purgeLoginAttempts() {
        return attemptRepository.deleteAttemptedBefore(clock.instant().minus(TimePolicy.LOGIN_ATTEMPT_RETENTION));
    }
}
