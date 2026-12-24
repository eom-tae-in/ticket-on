package com.ticketon.application.account.service;

import com.ticketon.application.account.port.out.AudienceAccountRepository;
import com.ticketon.application.account.port.out.MarketingMailRepository;
import com.ticketon.application.account.query.WaitingMarketingMail;
import com.ticketon.application.notification.port.in.SendNotificationCommand;
import com.ticketon.application.notification.port.in.SendNotificationUseCase;
import com.ticketon.common.ServiceSender;
import com.ticketon.domain.account.AudienceAccountStatus;
import com.ticketon.domain.notification.NotificationKind;
import com.ticketon.domain.notification.NotificationRecipient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** 광고 메일 한 통 — 한 사람이 트랜잭션 하나다. 한 사람의 실패가 다른 사람의 발송을 되돌리지 않는다. */
@Component
class MarketingMailDeliverer {

    private final MarketingMailRepository mailRepository;
    private final AudienceAccountRepository accountRepository;
    private final MarketingUnsubscribeLinks unsubscribeLinks;
    private final ServiceSender sender;
    private final SendNotificationUseCase sendNotificationUseCase;

    MarketingMailDeliverer(MarketingMailRepository mailRepository, AudienceAccountRepository accountRepository,
            MarketingUnsubscribeLinks unsubscribeLinks, ServiceSender sender, SendNotificationUseCase sendNotificationUseCase) {
        this.mailRepository = mailRepository;
        this.accountRepository = accountRepository;
        this.unsubscribeLinks = unsubscribeLinks;
        this.sender = sender;
        this.sendNotificationUseCase = sendNotificationUseCase;
    }

    /** 받을 사람 줄을 먼저 지워 두 벌이 돌아도 한 통만 간다. 보내기로 한 뒤 철회했으면 보내지 않는다. */
    @Transactional
    public boolean deliver(WaitingMarketingMail waiting) {
        long accountId = waiting.audienceAccountId();
        if (!mailRepository.removeWaiting(waiting) || accountRepository.findById(accountId)
                .filter(account -> account.status() == AudienceAccountStatus.ACTIVE && account.isMarketingAgreed()).isEmpty()) {
            return false;
        }
        sendNotificationUseCase.send(new SendNotificationCommand(NotificationRecipient.audience(accountId), NotificationKind.MARKETING_MAIL,
                waiting.mail().contentFor(sender, unsubscribeLinks.linkOf(accountId))));
        return true;
    }
}
