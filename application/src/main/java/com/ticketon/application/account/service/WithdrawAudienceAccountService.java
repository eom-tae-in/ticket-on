package com.ticketon.application.account.service;

import com.ticketon.application.account.port.in.AudienceWithdrawalCheckResult;
import com.ticketon.application.account.port.in.WithdrawAudienceAccountCommand;
import com.ticketon.application.account.port.in.WithdrawAudienceAccountUseCase;
import com.ticketon.application.account.port.out.AudienceAccountRepository;
import com.ticketon.application.account.port.out.AudienceBookingStatusPort;
import com.ticketon.application.account.port.out.AudienceServiceRecordRepository;
import com.ticketon.application.account.port.out.PasswordResetTokenRepository;
import com.ticketon.application.account.port.out.SessionTerminationPort;
import com.ticketon.domain.account.AccountErrorCode;
import com.ticketon.domain.account.AccountRef;
import com.ticketon.domain.account.AudienceAccount;
import com.ticketon.domain.account.AudiencePersonalInformation;
import com.ticketon.domain.account.PhoneNumber;
import com.ticketon.domain.error.RuleViolationException;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 관객 회원 탈퇴. 계정 줄을 맨 먼저 잠근다 — 결제창을 여는 요청도 계정 줄을 먼저 잠그므로, 티켓이 없는 것을 확인한 뒤 새 예매가 끼어들지 못한다.
 */
@Service
public class WithdrawAudienceAccountService implements WithdrawAudienceAccountUseCase {

    private final AudienceAccountRepository accountRepository;
    private final AudienceBookingStatusPort bookingStatusPort;
    private final AudienceServiceRecordRepository serviceRecordRepository;
    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final SessionTerminationPort sessionTerminationPort;
    private final Clock clock;

    WithdrawAudienceAccountService(AudienceAccountRepository accountRepository, AudienceBookingStatusPort bookingStatusPort,
            AudienceServiceRecordRepository serviceRecordRepository,
            PasswordResetTokenRepository passwordResetTokenRepository, SessionTerminationPort sessionTerminationPort, Clock clock) {
        this.accountRepository = accountRepository;
        this.bookingStatusPort = bookingStatusPort;
        this.serviceRecordRepository = serviceRecordRepository;
        this.passwordResetTokenRepository = passwordResetTokenRepository;
        this.sessionTerminationPort = sessionTerminationPort;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public AudienceWithdrawalCheckResult check(WithdrawAudienceAccountCommand command) {
        return new AudienceWithdrawalCheckResult(bookingStatusPort.countUpcomingTickets(command.account().id(), clock.instant()));
    }

    @Override
    @Transactional
    public void withdraw(WithdrawAudienceAccountCommand command) {
        AccountRef ref = command.account();
        AudienceAccount account = accountRepository.findByIdForUpdate(ref.id())
                .orElseThrow(() -> new IllegalStateException("로그인한 관객 계정이 없습니다: " + ref.principalName()));
        if (account.withdrawnAt().isPresent()) {
            throw new RuleViolationException(AccountErrorCode.AUDIENCE_WITHDRAWN);
        }
        Instant now = clock.instant();
        requireNothingLeft(ref.id(), now);

        AudiencePersonalInformation destroyed = account.personalInformation();
        Optional<PhoneNumber> blockedPhoneNumber = account.withdraw(now);
        accountRepository.saveWithdrawal(account);
        blockedPhoneNumber.ifPresent(phoneNumber -> accountRepository.blockPhoneNumber(phoneNumber, now));
        serviceRecordRepository.deleteAllOf(ref.id(), destroyed);
        passwordResetTokenRepository.deleteAllOf(ref);
        sessionTerminationPort.terminateAllSessions(ref);
    }

    private void requireNothingLeft(long accountId, Instant now) {
        int upcoming = bookingStatusPort.countUpcomingTickets(accountId, now);
        if (upcoming > 0) {
            throw new RuleViolationException(AccountErrorCode.AUDIENCE_HAS_UPCOMING_TICKETS, "계정 " + accountId + " — " + upcoming + "장");
        }
        if (bookingStatusPort.hasUnsettledPayment(accountId)) {
            throw new RuleViolationException(AccountErrorCode.AUDIENCE_PAYMENT_IN_PROGRESS, "계정 " + accountId);
        }
    }
}
