package com.ticketon.application.account.service;

import com.ticketon.application.account.port.in.PurgeUnverifiedSignUpsResult;
import com.ticketon.application.account.port.in.PurgeUnverifiedSignUpsUseCase;
import com.ticketon.application.account.port.out.UnverifiedSignUpRepository;
import java.time.Clock;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 제때 인증하지 않은 가입 지우기 — 언제까지 인증해야 하는지는 인증 링크의 유효 시간이 정한다. */
@Service
public class PurgeUnverifiedSignUpsService implements PurgeUnverifiedSignUpsUseCase {

    private final UnverifiedSignUpRepository unverifiedSignUpRepository;
    private final Clock clock;

    public PurgeUnverifiedSignUpsService(UnverifiedSignUpRepository unverifiedSignUpRepository, Clock clock) {
        this.unverifiedSignUpRepository = unverifiedSignUpRepository;
        this.clock = clock;
    }

    @Override
    @Transactional
    public PurgeUnverifiedSignUpsResult purgeUnverifiedSignUps() {
        Instant now = clock.instant();
        return new PurgeUnverifiedSignUpsResult(unverifiedSignUpRepository.deleteExpiredAudienceSignUps(now),
                unverifiedSignUpRepository.deleteExpiredStaffSignUps(now));
    }
}
