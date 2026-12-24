package com.ticketon.application.account.service;

import com.ticketon.application.account.port.out.AudienceAccountRepository;
import com.ticketon.application.account.port.out.MarketingReconfirmationRepository;
import com.ticketon.application.notification.port.in.SendNotificationCommand;
import com.ticketon.application.notification.port.in.SendNotificationUseCase;
import com.ticketon.common.KoreanTime;
import com.ticketon.common.ServiceSender;
import com.ticketon.domain.account.AudienceAccount;
import com.ticketon.domain.account.MarketingReconfirmation;
import com.ticketon.domain.notification.NotificationContent;
import com.ticketon.domain.notification.NotificationKind;
import com.ticketon.domain.notification.NotificationRecipient;
import java.time.Instant;
import java.util.Optional;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** 한 사람의 마케팅 수신 동의를 재확인한다. 계정을 잠그고 다시 봐서 그사이 철회한 사람과 이미 안내한 사람은 거른다. */
@Component
class MarketingReconfirmationNotifier {

    private final AudienceAccountRepository accountRepository;
    private final MarketingReconfirmationRepository reconfirmationRepository;
    private final MarketingUnsubscribeLinks unsubscribeLinks;
    private final ServiceSender sender;
    private final SendNotificationUseCase sendNotificationUseCase;

    MarketingReconfirmationNotifier(AudienceAccountRepository accountRepository, MarketingReconfirmationRepository reconfirmationRepository,
            MarketingUnsubscribeLinks unsubscribeLinks, ServiceSender sender, SendNotificationUseCase sendNotificationUseCase) {
        this.accountRepository = accountRepository;
        this.reconfirmationRepository = reconfirmationRepository;
        this.unsubscribeLinks = unsubscribeLinks;
        this.sender = sender;
        this.sendNotificationUseCase = sendNotificationUseCase;
    }

    @Transactional
    public boolean notifyIfDue(long accountId, Instant now) {
        Optional<Instant> agreedAt = accountRepository.findByIdForUpdate(accountId).flatMap(AudienceAccount::marketingAgreedAt)
                .filter(agreed -> MarketingReconfirmation.isDue(agreed, reconfirmationRepository.findLastNotifiedAt(accountId), now));
        if (agreedAt.isEmpty()) {
            return false;
        }
        reconfirmationRepository.add(accountId, now);
        sendNotificationUseCase.send(new SendNotificationCommand(NotificationRecipient.audience(accountId),
                NotificationKind.MARKETING_CONSENT_RECONFIRMED, new NotificationContent("마케팅 수신에 동의하신 지 2년이 되었습니다", """
                        %s에 신규 행사 소식 이메일을 받기로 동의하셨습니다.
                        계속 받으시려면 아무것도 하지 않으셔도 됩니다.

                        그만 받으려면 여기를 눌러 주세요: %s
                        마이페이지 알림 설정에서도 언제든 철회할 수 있습니다.

                        보낸 곳: %s
                        """.formatted(KoreanTime.toDate(agreedAt.get()), unsubscribeLinks.linkOf(accountId), sender.signature()))));
        return true;
    }
}
