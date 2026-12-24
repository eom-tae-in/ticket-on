package com.ticketon.application.account.service;

import com.ticketon.application.account.port.in.UnsubscribeMarketingUseCase;
import com.ticketon.application.account.port.out.AudienceAccountRepository;
import com.ticketon.application.account.port.out.MarketingUnsubscribeKeyRepository;
import com.ticketon.application.notification.port.in.SendNotificationUseCase;
import com.ticketon.domain.account.AccountErrorCode;
import com.ticketon.domain.account.AudienceAccount;
import com.ticketon.domain.account.AudienceAccountStatus;
import com.ticketon.domain.account.ConsentItem;
import com.ticketon.domain.account.MarketingUnsubscribeKey;
import com.ticketon.domain.error.NotFoundException;
import java.time.Clock;
import java.time.Instant;
import java.util.OptionalLong;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UnsubscribeMarketingService implements UnsubscribeMarketingUseCase {

    private final MarketingUnsubscribeKeyRepository keyRepository;
    private final AudienceAccountRepository accountRepository;
    private final SendNotificationUseCase sendNotificationUseCase;
    private final Clock clock;

    UnsubscribeMarketingService(MarketingUnsubscribeKeyRepository keyRepository, AudienceAccountRepository accountRepository,
            SendNotificationUseCase sendNotificationUseCase, Clock clock) {
        this.keyRepository = keyRepository;
        this.accountRepository = accountRepository;
        this.sendNotificationUseCase = sendNotificationUseCase;
        this.clock = clock;
    }

    @Override
    @Transactional
    public Instant unsubscribe(String key) {
        long accountId = (MarketingUnsubscribeKey.isValid(key) ? keyRepository.findAccountId(new MarketingUnsubscribeKey(key))
                : OptionalLong.empty()).orElseThrow(UnsubscribeMarketingService::invalidLink);
        AudienceAccount account = accountRepository.findByIdForUpdate(accountId)
                .filter(found -> found.status() != AudienceAccountStatus.WITHDRAWN)
                .orElseThrow(UnsubscribeMarketingService::invalidLink);
        account.changeMarketingConsent(false, clock.instant()).ifPresent(withdrawal -> {
            accountRepository.addConsentRecord(accountId, withdrawal);
            sendNotificationUseCase.send(MarketingConsentChangedNotice.commandFor(accountId, withdrawal));
        });
        return account.latestConsent(ConsentItem.MARKETING).orElseThrow().recordedAt();
    }

    private static NotFoundException invalidLink() {
        return new NotFoundException(AccountErrorCode.UNSUBSCRIBE_LINK_INVALID, "수신 거부 링크");
    }
}
