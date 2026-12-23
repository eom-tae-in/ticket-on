package com.ticketon.application.account.service;

import com.ticketon.application.account.port.in.LogInAudienceCommand;
import com.ticketon.application.account.port.in.LogInAudienceResult;
import com.ticketon.application.account.port.in.LogInAudienceUseCase;
import com.ticketon.application.account.port.out.AudienceAccountRepository;
import com.ticketon.application.account.port.out.PasswordHashPort;
import com.ticketon.domain.account.AccountErrorCode;
import com.ticketon.domain.account.AccountKind;
import com.ticketon.domain.account.AccountRef;
import com.ticketon.domain.account.AudienceAccount;
import com.ticketon.domain.account.AudienceAccountStatus;
import com.ticketon.domain.account.AudienceAction;
import com.ticketon.domain.account.LoginAttemptKey;
import com.ticketon.domain.account.PasswordHash;
import com.ticketon.domain.error.RuleViolationException;
import java.util.Optional;
import org.springframework.stereotype.Service;

/**
 * 관객 로그인 — 이메일로 가입한 계정을 찾아 비밀번호를 확인하고, 로그인할 수 있는 상태인지는 계정({@link AudienceAccount#can})에 묻는다.
 * <p>
 * <b>실패는 까닭과 상관없이 한 가지로 알린다</b>({@link AccountErrorCode#AUDIENCE_LOGIN_FAILED}). 문구뿐 아니라 걸리는 시간도 같게
 * 한다: 계정이 없거나 비밀번호를 정하지 않은 계정(카카오·구글로 가입)이면 비교할 해시가 없어도 같은 만큼 시간을 들이고
 * ({@link PasswordHashPort#simulateMatching}), 상태는 비밀번호가 맞은 뒤에 본다. 까닭은 로그에만 남긴다.
 * 비밀번호까지 맞은 인증 대기 계정에만 인증이 필요하다고 따로 알린다({@link AccountErrorCode#AUDIENCE_LOGIN_EMAIL_NOT_VERIFIED}).
 * <p>
 * 이어서 여러 번 틀리면 잠시 막는다({@link LoginAttemptGuard}).
 */
@Service
public class LogInAudienceService implements LogInAudienceUseCase {

    private final AudienceAccountRepository accountRepository;
    private final PasswordHashPort passwordHashPort;
    private final LoginAttemptGuard loginAttemptGuard;

    LogInAudienceService(AudienceAccountRepository accountRepository, PasswordHashPort passwordHashPort,
            LoginAttemptGuard loginAttemptGuard) {
        this.accountRepository = accountRepository;
        this.passwordHashPort = passwordHashPort;
        this.loginAttemptGuard = loginAttemptGuard;
    }

    @Override
    public LogInAudienceResult logIn(LogInAudienceCommand command) {
        LoginAttemptKey attemptKey = new LoginAttemptKey(AccountKind.AUDIENCE, command.email(), command.clientAddress());
        loginAttemptGuard.begin(attemptKey);
        Optional<AudienceAccount> registeredAccount = accountRepository.findRegisteredByEmail(command.email());
        if (registeredAccount.isEmpty()) {
            passwordHashPort.simulateMatching(command.password());
            throw loginFailed("그 이메일로 가입한 계정 없음");
        }
        AudienceAccount account = registeredAccount.get();
        long accountId = account.id().orElseThrow(() -> new IllegalStateException("저장소에서 읽은 관객 계정에 id가 없습니다"));
        Optional<PasswordHash> passwordHash = account.passwordHash();
        if (passwordHash.isEmpty()) {
            passwordHashPort.simulateMatching(command.password());
            throw loginFailed("계정 " + accountId + " 비밀번호를 정하지 않음(카카오·구글로 가입)");
        }
        if (!passwordHashPort.matches(command.password(), passwordHash.get())) {
            throw loginFailed("계정 " + accountId + " 비밀번호 틀림");
        }
        loginAttemptGuard.succeed(attemptKey);
        if (account.status() == AudienceAccountStatus.PENDING_VERIFICATION) {
            throw new RuleViolationException(AccountErrorCode.AUDIENCE_LOGIN_EMAIL_NOT_VERIFIED, "계정 " + accountId);
        }
        if (!account.can(AudienceAction.LOG_IN)) {
            throw loginFailed("계정 " + accountId + " 로그인할 수 없는 상태: " + account.status());
        }
        return new LogInAudienceResult(AccountRef.of(AccountKind.AUDIENCE, accountId));
    }

    private static RuleViolationException loginFailed(String reasonForLog) {
        return new RuleViolationException(AccountErrorCode.AUDIENCE_LOGIN_FAILED, reasonForLog);
    }
}
