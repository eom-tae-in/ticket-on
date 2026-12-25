package com.ticketon.application.account.service;

import com.ticketon.application.account.port.in.ResendVerificationMailCommand;
import com.ticketon.application.account.port.in.ResendVerificationMailUseCase;
import com.ticketon.application.account.port.out.AudienceAccountRepository;
import com.ticketon.application.account.port.out.EmailVerificationTokenRepository;
import com.ticketon.application.account.port.out.StaffAccountRepository;
import com.ticketon.application.account.port.out.StaffEmailVerificationTokenRepository;
import com.ticketon.application.notification.port.out.EmailSendPort;
import com.ticketon.common.TokenGenerator;
import com.ticketon.common.WebAddress;
import com.ticketon.domain.account.AudienceAccount;
import com.ticketon.domain.account.AudienceAccountStatus;
import com.ticketon.domain.account.EmailAddress;
import com.ticketon.domain.account.EmailVerificationToken;
import com.ticketon.domain.account.StaffAccount;
import com.ticketon.domain.account.StaffAccountStatus;
import com.ticketon.domain.account.StaffEmailVerificationToken;
import com.ticketon.domain.notification.EmailMessage;
import com.ticketon.domain.notification.SendResult;
import com.ticketon.domain.policy.TimePolicy;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.OptionalLong;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 인증 메일 다시 보내기 — 그 이메일의 가입을 잠그고, 아직 인증을 기다리면 앞의 링크를 대체한 뒤 새 링크를 보낸다. 가입이 없거나 이미 인증했으면
 * 아무것도 하지 않는다. 메일을 보낸 지 1분이 지나지 않았을 때도 마찬가지다.
 * <p>
 * 계정을 먼저 잠가 같은 가입의 요청이 겹쳐도 쓸 수 있는 링크는 하나만 남고, 제때 인증하지 않은 가입을 지우는 작업과 엇갈리지 않는다.
 * <b>메일을 보내지 못하면 새 링크를 되돌린다</b> — 받지 못한 링크가 앞의 링크를 대체한 채 남지 않게. 메일은 저장을 모두 마친 뒤 마지막에 보낸다.
 */
@Service
public class ResendVerificationMailService implements ResendVerificationMailUseCase {

    private final AudienceAccountRepository audienceAccountRepository;
    private final EmailVerificationTokenRepository audienceTokenRepository;
    private final StaffAccountRepository staffAccountRepository;
    private final StaffEmailVerificationTokenRepository staffTokenRepository;
    private final EmailSendPort emailSendPort;
    private final TokenGenerator tokenGenerator;
    private final WebAddress webAddress;
    private final Clock clock;

    public ResendVerificationMailService(AudienceAccountRepository audienceAccountRepository,
            EmailVerificationTokenRepository audienceTokenRepository, StaffAccountRepository staffAccountRepository,
            StaffEmailVerificationTokenRepository staffTokenRepository, EmailSendPort emailSendPort,
            TokenGenerator tokenGenerator, WebAddress webAddress, Clock clock) {
        this.audienceAccountRepository = audienceAccountRepository;
        this.audienceTokenRepository = audienceTokenRepository;
        this.staffAccountRepository = staffAccountRepository;
        this.staffTokenRepository = staffTokenRepository;
        this.emailSendPort = emailSendPort;
        this.tokenGenerator = tokenGenerator;
        this.webAddress = webAddress;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void resend(ResendVerificationMailCommand command) {
        switch (command.accountKind()) {
            case AUDIENCE -> resendToAudience(command.email(), command.returnPath());
            case STAFF -> resendToStaff(command.email(), command.returnPath());
            case ADMIN, CHECKIN -> throw new IllegalArgumentException("이메일 인증을 하지 않는 계정 종류입니다: " + command.accountKind());
        }
    }

    private void resendToAudience(EmailAddress email, Optional<String> returnPath) {
        audienceAccountRepository.findRegisteredByEmail(email)
                .flatMap(account -> audienceAccountRepository.findByIdForUpdate(idOf(account.id())))
                .filter(account -> account.status() == AudienceAccountStatus.PENDING_VERIFICATION)
                .ifPresent(account -> issueAndSend(account, returnPath));
    }

    private void resendToStaff(EmailAddress email, Optional<String> returnPath) {
        staffAccountRepository.findRegisteredByEmail(email)
                .flatMap(account -> staffAccountRepository.findByIdForUpdate(idOf(account.id())))
                .filter(account -> account.status() == StaffAccountStatus.PENDING_VERIFICATION)
                .ifPresent(account -> issueAndSend(account, returnPath));
    }

    private void issueAndSend(AudienceAccount account, Optional<String> returnPath) {
        Instant now = clock.instant();
        long accountId = idOf(account.id());
        if (audienceTokenRepository.existsIssuedAfter(accountId, now.minus(TimePolicy.ACCOUNT_LINK_MAIL_INTERVAL))) {
            return;
        }
        EmailVerificationToken token = EmailVerificationToken.issue(
                tokenGenerator.urlSafe(EmailVerificationToken.LENGTH), accountId, now);
        audienceTokenRepository.replaceTokensOf(accountId, now);
        audienceTokenRepository.add(token);
        send(EmailVerificationMail.toAudience(account.personalInformation().email(), token, returnPath, webAddress),
                "계정 " + accountId);
    }

    private void issueAndSend(StaffAccount account, Optional<String> returnPath) {
        Instant now = clock.instant();
        long accountId = idOf(account.id());
        if (staffTokenRepository.existsIssuedAfter(accountId, now.minus(TimePolicy.ACCOUNT_LINK_MAIL_INTERVAL))) {
            return;
        }
        StaffEmailVerificationToken token = StaffEmailVerificationToken.issue(
                tokenGenerator.urlSafe(EmailVerificationToken.LENGTH), accountId, now);
        staffTokenRepository.replaceTokensOf(accountId, now);
        staffTokenRepository.add(token);
        send(EmailVerificationMail.toStaff(account.personalInformation().email(), token, returnPath, webAddress),
                "운영진 계정 " + accountId);
    }

    private void send(EmailMessage mail, String recipientForLog) {
        if (emailSendPort.send(mail) instanceof SendResult.Failure failure) {
            throw new IllegalStateException("이메일 인증 메일을 다시 보내지 못해 새 링크를 되돌립니다 (" + recipientForLog + "): "
                    + failure.reason());
        }
    }

    private static long idOf(OptionalLong id) {
        return id.orElseThrow(() -> new IllegalStateException("저장소에서 읽은 계정에 id가 없습니다"));
    }
}
