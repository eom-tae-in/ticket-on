package com.ticketon.api.admin;

import com.ticketon.application.admin.port.in.CreateFirstSuperAdminCommand;
import com.ticketon.application.admin.port.in.CreateFirstSuperAdminUseCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * 서버가 뜰 때 맨 처음 최고 관리자를 만든다 — 최고 관리자가 한 명도 없을 때만(docs/01 "맨 처음 최고 관리자는 서버 설정으로 만듭니다").
 * <p>
 * 이메일과 비밀번호는 환경 변수 FIRST_SUPER_ADMIN_EMAIL · FIRST_SUPER_ADMIN_PASSWORD로만 받는다. 만든 뒤에는 쓰지 않으므로 지워도 된다. 값은 기록에
 * 남기지 않는다. 만들어야 하는데 값이 형식에 맞지 않으면 서버가 뜨지 않는다 — 관리자 없이 운영을 시작하지 않게.
 */
@Component
public class FirstSuperAdminInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(FirstSuperAdminInitializer.class);

    private final CreateFirstSuperAdminUseCase createFirstSuperAdminUseCase;
    private final CreateFirstSuperAdminCommand command;

    public FirstSuperAdminInitializer(CreateFirstSuperAdminUseCase createFirstSuperAdminUseCase,
            @Value("${ticketon.first-super-admin.email}") String email,
            @Value("${ticketon.first-super-admin.password}") String password) {
        this.createFirstSuperAdminUseCase = createFirstSuperAdminUseCase;
        this.command = new CreateFirstSuperAdminCommand(email, password);
    }

    @Override
    public void run(ApplicationArguments arguments) {
        switch (createFirstSuperAdminUseCase.createIfAbsent(command)) {
            case CREATED -> log.info("맨 처음 최고 관리자를 만들었습니다. FIRST_SUPER_ADMIN_EMAIL · FIRST_SUPER_ADMIN_PASSWORD는 이제 지워도 됩니다.");
            case NOT_CONFIGURED -> log.warn("최고 관리자가 없습니다. FIRST_SUPER_ADMIN_EMAIL · FIRST_SUPER_ADMIN_PASSWORD를 넣고 서버를 다시 띄워 주세요.");
            case ALREADY_EXISTS -> { }
        }
    }
}
