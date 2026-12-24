package com.ticketon.application.checkin.service;

import com.ticketon.application.account.port.out.PasswordHashPort;
import com.ticketon.application.account.service.LoginAttemptGuard;
import com.ticketon.application.checkin.port.in.LogInCheckinCommand;
import com.ticketon.application.checkin.port.in.LogInCheckinUseCase;
import com.ticketon.application.checkin.port.out.CheckinAccountRepository;
import com.ticketon.domain.account.AccountKind;
import com.ticketon.domain.account.AccountRef;
import com.ticketon.domain.account.LoginAttemptKey;
import com.ticketon.domain.checkin.CheckinAccount;
import com.ticketon.domain.checkin.CheckinErrorCode;
import com.ticketon.domain.checkin.CheckinLoginId;
import com.ticketon.domain.error.RuleViolationException;
import java.util.Optional;
import org.springframework.stereotype.Service;

/**
 * 검표 계정 로그인 — 운영진 로그인과 같은 순서다. 없는 아이디도 같은 문구로, 같은 만큼 시간을 들여 답한다. 이어서 틀리면 잠시 막는다. 행사가 끝났다는 답은
 * 비밀번호가 맞은 뒤에만 한다.
 */
@Service
public class LogInCheckinService implements LogInCheckinUseCase {

    private final CheckinAccountRepository accountRepository;
    private final PasswordHashPort passwordHashPort;
    private final LoginAttemptGuard loginAttemptGuard;
    private final CheckinDesks desks;

    LogInCheckinService(CheckinAccountRepository accountRepository, PasswordHashPort passwordHashPort, LoginAttemptGuard loginAttemptGuard,
            CheckinDesks desks) {
        this.accountRepository = accountRepository;
        this.passwordHashPort = passwordHashPort;
        this.loginAttemptGuard = loginAttemptGuard;
        this.desks = desks;
    }

    @Override
    public AccountRef logIn(LogInCheckinCommand command) {
        LoginAttemptKey attemptKey = new LoginAttemptKey(AccountKind.CHECKIN, command.loginId().strip(), command.clientAddress());
        loginAttemptGuard.begin(attemptKey);
        Optional<CheckinAccount> found = CheckinLoginId.isValid(command.loginId())
                ? accountRepository.findByLoginId(CheckinLoginId.of(command.loginId()))
                : Optional.empty();
        if (found.isEmpty()) {
            passwordHashPort.simulateMatching(command.password());
            throw new RuleViolationException(CheckinErrorCode.CHECKIN_LOGIN_FAILED, "그 검표 아이디 없음");
        }
        CheckinAccount account = found.get();
        long accountId = account.id().orElseThrow();
        if (!passwordHashPort.matches(command.password(), account.passwordHash())) {
            throw new RuleViolationException(CheckinErrorCode.CHECKIN_LOGIN_FAILED, "검표 계정 " + accountId + " 비밀번호 틀림");
        }
        loginAttemptGuard.succeed(attemptKey);
        desks.requireOpen(account.eventId());
        return AccountRef.of(AccountKind.CHECKIN, accountId);
    }
}
