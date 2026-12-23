package com.ticketon.application.admin.service;

import com.ticketon.application.account.port.out.AdminAccountRepository;
import com.ticketon.application.account.port.out.PasswordHashPort;
import com.ticketon.application.admin.port.in.CreateFirstSuperAdminCommand;
import com.ticketon.application.admin.port.in.CreateFirstSuperAdminResult;
import com.ticketon.application.admin.port.in.CreateFirstSuperAdminUseCase;
import com.ticketon.domain.account.AdminAccount;
import com.ticketon.domain.account.EmailAddress;
import com.ticketon.domain.account.NewPassword;
import com.ticketon.domain.error.ConflictException;
import java.time.Clock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 맨 처음 최고 관리자 만들기 — 최고 관리자가 있는지 보고, 없으면 서버 설정의 이메일과 비밀번호로 하나 만든다.
 * <p>
 * 서버 두 대가 동시에 처음 떠도 하나만 남는다 — 같은 이메일이라 늦은 쪽의 저장이 충돌로 막히고, 그때는 이미 있는 것으로 본다.
 * <p>
 * 관리자 조작 기록은 남기지 않는다 — 로그인한 관리자가 한 조작이 아니라 가리킬 사람이 없다. 언제 만들었는지는 계정의 발급 일시에 남는다.
 */
@Service
public class CreateFirstSuperAdminService implements CreateFirstSuperAdminUseCase {

    private final AdminAccountRepository adminAccountRepository;
    private final PasswordHashPort passwordHashPort;
    private final Clock clock;

    public CreateFirstSuperAdminService(AdminAccountRepository adminAccountRepository, PasswordHashPort passwordHashPort, Clock clock) {
        this.adminAccountRepository = adminAccountRepository;
        this.passwordHashPort = passwordHashPort;
        this.clock = clock;
    }

    @Override
    @Transactional
    public CreateFirstSuperAdminResult createIfAbsent(CreateFirstSuperAdminCommand command) {
        if (adminAccountRepository.existsSuperAdmin()) {
            return CreateFirstSuperAdminResult.ALREADY_EXISTS;
        }
        if (command.isEmpty()) {
            return CreateFirstSuperAdminResult.NOT_CONFIGURED;
        }
        if (command.email() == null || command.password() == null) {
            throw new IllegalArgumentException("맨 처음 최고 관리자의 이메일과 비밀번호를 모두 적어야 합니다");
        }
        EmailAddress email = EmailAddress.of(command.email());
        NewPassword password = new NewPassword(command.password());
        try {
            adminAccountRepository.add(AdminAccount.firstSuperAdmin(email, passwordHashPort.hash(password), clock.instant()));
            return CreateFirstSuperAdminResult.CREATED;
        } catch (ConflictException anotherServerCreatedFirst) {
            return CreateFirstSuperAdminResult.ALREADY_EXISTS;
        }
    }
}
