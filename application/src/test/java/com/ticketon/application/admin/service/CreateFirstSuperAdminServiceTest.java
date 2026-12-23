package com.ticketon.application.admin.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import com.ticketon.application.admin.port.in.CreateFirstSuperAdminCommand;
import com.ticketon.application.admin.port.in.CreateFirstSuperAdminResult;
import com.ticketon.common.MutableClock;
import com.ticketon.domain.account.AdminGrade;
import java.time.LocalDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("맨 처음 최고 관리자 만들기 유스케이스 (docs/01 \"맨 처음 최고 관리자는 서버 설정으로 만듭니다\")")
class CreateFirstSuperAdminServiceTest {

    private static final String EMAIL = "dohyun@ticket-on.example";
    private static final String PASSWORD = "dohyun-admin-1234";

    private final FakeAdminAccountRepository accountRepository = new FakeAdminAccountRepository();
    private final MutableClock clock = MutableClock.at(LocalDateTime.of(2027, 1, 4, 9, 0));
    private final CreateFirstSuperAdminService service = new CreateFirstSuperAdminService(accountRepository, new FakePasswordHashPort(),
            clock);

    @Test
    @DisplayName("한 명도 없으면 서버 설정의 이메일 · 비밀번호로 최고 관리자를 만든다")
    void createsWhenNone() {
        assertThat(create(EMAIL, PASSWORD)).isEqualTo(CreateFirstSuperAdminResult.CREATED);

        assertThat(accountRepository.savedAccounts()).singleElement().satisfies(account -> {
            assertThat(account.email().value()).isEqualTo(EMAIL);
            assertThat(account.passwordHash()).isEqualTo(FakePasswordHashPort.hashOf(PASSWORD));
            assertThat(account.grade()).isEqualTo(AdminGrade.SUPER_ADMIN);
            assertThat(account.issuedAt()).isEqualTo(clock.instant());
        });
    }

    @Test
    @DisplayName("이미 있으면 설정을 무시한다 — 다른 이메일로 바꿔 다시 띄우거나 형식이 틀려도 그대로다")
    void ignoredWhenExists() {
        create(EMAIL, PASSWORD);

        assertThat(create("other@ticket-on.example", "other-admin-1234")).isEqualTo(CreateFirstSuperAdminResult.ALREADY_EXISTS);
        assertThat(create("이메일 아님", "1")).isEqualTo(CreateFirstSuperAdminResult.ALREADY_EXISTS);

        assertThat(accountRepository.savedAccounts()).hasSize(1);
    }

    @Test
    @DisplayName("관리자만 있고 최고 관리자가 없어도 만든다")
    void createsWhenOnlyAdmins() {
        accountRepository.store("admin@ticket-on.example", FakePasswordHashPort.hashOf("admin-1234"), AdminGrade.ADMIN, clock.instant());

        assertThat(create(EMAIL, PASSWORD)).isEqualTo(CreateFirstSuperAdminResult.CREATED);
    }

    @Test
    @DisplayName("설정이 비어 있으면 만들지 않고, 하나만 적었거나 형식에 맞지 않으면 만들지 않고 알린다")
    void notConfiguredOrInvalid() {
        assertThat(create("", "")).isEqualTo(CreateFirstSuperAdminResult.NOT_CONFIGURED);
        assertThat(create(null, null)).isEqualTo(CreateFirstSuperAdminResult.NOT_CONFIGURED);
        assertThatIllegalArgumentException().isThrownBy(() -> create(EMAIL, ""));
        assertThatIllegalArgumentException().isThrownBy(() -> create(null, PASSWORD));
        assertThatIllegalArgumentException().isThrownBy(() -> create("dohyun", PASSWORD));

        assertThat(accountRepository.savedAccounts()).isEmpty();
    }

    @Test
    @DisplayName("다른 서버가 동시에 먼저 만들었으면 이미 있는 것으로 본다")
    void anotherServerWins() {
        accountRepository.letAnotherIssueWinNextAdd();

        assertThat(create(EMAIL, PASSWORD)).isEqualTo(CreateFirstSuperAdminResult.ALREADY_EXISTS);
    }

    @Test
    @DisplayName("입력을 문자열로 바꾸면 이메일과 비밀번호를 가린다")
    void commandMasksSecrets() {
        assertThat(new CreateFirstSuperAdminCommand(EMAIL, PASSWORD).toString()).doesNotContain(EMAIL, PASSWORD);
    }

    private CreateFirstSuperAdminResult create(String email, String password) {
        return service.createIfAbsent(new CreateFirstSuperAdminCommand(email, password));
    }
}
