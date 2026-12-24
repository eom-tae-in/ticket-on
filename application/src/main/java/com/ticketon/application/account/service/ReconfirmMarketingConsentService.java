package com.ticketon.application.account.service;

import com.ticketon.application.account.port.in.ReconfirmMarketingConsentUseCase;
import com.ticketon.application.account.port.out.MarketingReconfirmationRepository;
import com.ticketon.domain.account.MarketingReconfirmation;
import java.time.Clock;
import java.time.Instant;
import org.springframework.stereotype.Service;

@Service
public class ReconfirmMarketingConsentService implements ReconfirmMarketingConsentUseCase {

    private final MarketingReconfirmationRepository reconfirmationRepository;
    private final MarketingReconfirmationNotifier notifier;
    private final Clock clock;

    ReconfirmMarketingConsentService(MarketingReconfirmationRepository reconfirmationRepository, MarketingReconfirmationNotifier notifier,
            Clock clock) {
        this.reconfirmationRepository = reconfirmationRepository;
        this.notifier = notifier;
        this.clock = clock;
    }

    @Override
    public int notifyDue() {
        Instant now = clock.instant();
        return EachIndependently.count("마케팅 수신 동의 재확인", reconfirmationRepository.findDueAccountIds(MarketingReconfirmation.cutoff(now)),
                accountId -> notifier.notifyIfDue(accountId, now));
    }
}
