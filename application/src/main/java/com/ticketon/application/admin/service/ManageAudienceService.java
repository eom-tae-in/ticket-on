package com.ticketon.application.admin.service;

import com.ticketon.application.account.port.out.AdminAccountRepository;
import com.ticketon.application.account.port.out.AudienceAccountRepository;
import com.ticketon.application.admin.port.in.FoundAudienceResult;
import com.ticketon.application.admin.port.in.ManageAudienceUseCase;
import com.ticketon.application.admin.port.out.AudienceFactsQueryPort;
import com.ticketon.application.notification.port.in.SendNotificationCommand;
import com.ticketon.application.notification.port.in.SendNotificationUseCase;
import com.ticketon.domain.account.AccountErrorCode;
import com.ticketon.domain.account.AccountRef;
import com.ticketon.domain.account.AdminAccount;
import com.ticketon.domain.account.AdminAction;
import com.ticketon.domain.account.AudienceAccount;
import com.ticketon.domain.account.AudienceAccountStatus;
import com.ticketon.domain.account.EmailAddress;
import com.ticketon.domain.account.PhoneNumber;
import com.ticketon.domain.admin.AdminOperationRecord;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.notification.NotificationContent;
import com.ticketon.domain.notification.NotificationKind;
import com.ticketon.domain.notification.NotificationRecipient;
import com.ticketon.domain.policy.ProposedPolicy;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 관객 이용 정지. 세션은 끊지 않는다 — 산 표를 보고 취소할 수 있어야 한다. 막는 일은 예매 · 변경 · 신고가 계정의 상태로 한다. */
@Service
public class ManageAudienceService implements ManageAudienceUseCase {

    private final AdminAccountRepository adminAccountRepository;
    private final AudienceAccountRepository audienceAccountRepository;
    private final AudienceFactsQueryPort audienceFactsQueryPort;
    private final AdminOperationRecorder operationRecorder;
    private final SendNotificationUseCase sendNotificationUseCase;
    private final Clock clock;

    ManageAudienceService(AdminAccountRepository adminAccountRepository, AudienceAccountRepository audienceAccountRepository,
            AudienceFactsQueryPort audienceFactsQueryPort, AdminOperationRecorder operationRecorder,
            SendNotificationUseCase sendNotificationUseCase, Clock clock) {
        this.adminAccountRepository = adminAccountRepository;
        this.audienceAccountRepository = audienceAccountRepository;
        this.audienceFactsQueryPort = audienceFactsQueryPort;
        this.operationRecorder = operationRecorder;
        this.sendNotificationUseCase = sendNotificationUseCase;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public FoundAudienceResult find(AccountRef admin, String emailOrPhoneNumber) {
        permitted(admin);
        AudienceAccount found = search(emailOrPhoneNumber.strip())
                .orElseThrow(() -> new NotFoundException(AccountErrorCode.AUDIENCE_NOT_FOUND, "사용자 찾기"));
        return new FoundAudienceResult(found, audienceFactsQueryPort.read(found.id().orElseThrow(),
                clock.instant().minus(Duration.ofDays(ProposedPolicy.RECENT_REPORT_DAYS))));
    }

    private Optional<AudienceAccount> search(String keyword) {
        if (PhoneNumber.isValid(keyword)) {
            return audienceAccountRepository.findRegisteredByPhoneNumber(PhoneNumber.of(keyword));
        }
        return EmailAddress.isValid(keyword) ? audienceAccountRepository.findRegisteredByEmail(EmailAddress.of(keyword)) : Optional.empty();
    }

    @Override
    @Transactional
    public void suspend(AccountRef admin, long audienceAccountId, String reason) {
        AccountRef permitted = permitted(admin);
        AudienceAccount account = lock(audienceAccountId);
        Instant now = clock.instant();
        account.suspend(reason, now);
        audienceAccountRepository.saveSuspension(account);
        operationRecorder.record(AdminOperationRecord.audienceSuspended(permitted, audienceAccountId, reason, now));
        notify(audienceAccountId, NotificationKind.AUDIENCE_SUSPENDED, "이용이 정지되었습니다", """
                운영 정책에 따라 이용이 정지되었습니다.
                사유: %s

                새 예매와 예매 변경, 신고를 할 수 없습니다.
                이미 산 표는 그대로 쓸 수 있고, 로그인해서 표를 보거나 취소할 수 있습니다.
                이의가 있으면 문의해 주세요.
                """.formatted(reason.strip()));
    }

    @Override
    @Transactional
    public void lift(AccountRef admin, long audienceAccountId) {
        AccountRef permitted = permitted(admin);
        AudienceAccount account = lock(audienceAccountId);
        Instant now = clock.instant();
        account.lift(now);
        audienceAccountRepository.saveSuspension(account);
        operationRecorder.record(AdminOperationRecord.audienceSuspensionLifted(permitted, audienceAccountId, now));
        notify(audienceAccountId, NotificationKind.AUDIENCE_SUSPENSION_LIFTED, "이용 정지가 해제되었습니다",
                "이용 정지가 해제되었습니다. 이제 예매와 예매 변경, 신고를 다시 할 수 있습니다.\n");
    }

    private AudienceAccount lock(long audienceAccountId) {
        return audienceAccountRepository.findByIdForUpdate(audienceAccountId).filter(account -> account.status() != AudienceAccountStatus.WITHDRAWN)
                .orElseThrow(() -> new NotFoundException(AccountErrorCode.AUDIENCE_NOT_FOUND, "관객 " + audienceAccountId));
    }

    private void notify(long audienceAccountId, NotificationKind kind, String title, String body) {
        sendNotificationUseCase.send(new SendNotificationCommand(NotificationRecipient.audience(audienceAccountId), kind,
                new NotificationContent(title, body)));
    }

    private AccountRef permitted(AccountRef admin) {
        AdminAccount account = ReviewingAdmin.of(adminAccountRepository, admin);
        account.requirePermission(AdminAction.SUSPEND_AUDIENCE);
        return account.accountRef();
    }
}
