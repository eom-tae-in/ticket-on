package com.ticketon.application.admin.service;

import com.ticketon.application.account.port.out.AdminAccountRepository;
import com.ticketon.application.account.port.out.MarketingMailRepository;
import com.ticketon.application.account.query.AddedMarketingMail;
import com.ticketon.application.admin.port.in.MarketingOverviewResult;
import com.ticketon.application.admin.port.in.SendMarketingMailUseCase;
import com.ticketon.application.notification.port.in.SendNotificationCommand;
import com.ticketon.application.notification.port.in.SendNotificationUseCase;
import com.ticketon.common.KoreanTime;
import com.ticketon.common.ServiceSender;
import com.ticketon.domain.account.AccountErrorCode;
import com.ticketon.domain.account.AccountRef;
import com.ticketon.domain.account.AdminAccount;
import com.ticketon.domain.account.AdminAction;
import com.ticketon.domain.admin.AdminOperationRecord;
import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.notification.ContactPoint;
import com.ticketon.domain.notification.MarketingMail;
import com.ticketon.domain.notification.NotificationKind;
import com.ticketon.domain.notification.NotificationRecipient;
import com.ticketon.domain.policy.ProposedPolicy;
import java.time.Clock;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SendMarketingMailService implements SendMarketingMailUseCase {

    private static final String TEST_UNSUBSCRIBE = "받는 분마다 다른 링크가 들어갑니다";

    private final AdminAccountRepository adminAccountRepository;
    private final MarketingMailRepository mailRepository;
    private final AdminOperationRecorder operationRecorder;
    private final SendNotificationUseCase sendNotificationUseCase;
    private final ServiceSender sender;
    private final Clock clock;

    SendMarketingMailService(AdminAccountRepository adminAccountRepository, MarketingMailRepository mailRepository,
            AdminOperationRecorder operationRecorder, SendNotificationUseCase sendNotificationUseCase, ServiceSender sender, Clock clock) {
        this.adminAccountRepository = adminAccountRepository;
        this.mailRepository = mailRepository;
        this.operationRecorder = operationRecorder;
        this.sendNotificationUseCase = sendNotificationUseCase;
        this.sender = sender;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public MarketingOverviewResult overview(AccountRef admin) {
        permitted(admin);
        return new MarketingOverviewResult(mailRepository.countRecipients(), sender,
                mailRepository.findRecent(ProposedPolicy.MARKETING_MAIL_RECENT_COUNT));
    }

    @Override
    @Transactional
    public void sendTest(AccountRef admin, MarketingMail mail) {
        AdminAccount account = permitted(admin);
        sendNotificationUseCase.send(new SendNotificationCommand(NotificationRecipient.contact(ContactPoint.emailOnly(account.email())),
                NotificationKind.MARKETING_MAIL, mail.contentFor(sender, TEST_UNSUBSCRIBE)));
    }

    @Override
    @Transactional
    public int send(AccountRef admin, MarketingMail mail) {
        AdminAccount account = permitted(admin);
        Instant now = clock.instant();
        if (mailRepository.existsSame(mail, KoreanTime.startOfDay(KoreanTime.toDate(now)))) {
            throw new RuleViolationException(AccountErrorCode.MARKETING_MAIL_ALREADY_SENT, "제목 " + mail.title());
        }
        AddedMarketingMail added = mailRepository.add(mail, account.accountRef().id(), now)
                .orElseThrow(() -> new RuleViolationException(AccountErrorCode.MARKETING_RECIPIENT_NOT_FOUND, "받을 사람 0명"));
        operationRecorder.record(AdminOperationRecord.marketingMailSent(account.accountRef(), added.id(), mail.title(), added.recipients(), now));
        return added.recipients();
    }

    private AdminAccount permitted(AccountRef admin) {
        AdminAccount account = ReviewingAdmin.of(adminAccountRepository, admin);
        account.requirePermission(AdminAction.SEND_MARKETING_EMAIL);
        return account;
    }
}
