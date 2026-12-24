package com.ticketon.domain.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ticketon.domain.error.RuleViolationException;
import java.time.Instant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("관객 회원 탈퇴")
class AudienceAccountWithdrawalTest {

    private static final Instant NOW = Instant.parse("2027-01-05T03:00:00Z");

    @Test
    @DisplayName("탈퇴하면 개인정보와 동의 기록이 없어지고, 번호는 차단하지 않는다")
    void destroysPersonalInformation() {
        AudienceAccount account = AudienceAccountFixtures.activeAccount();

        assertThat(account.withdraw(NOW)).isEmpty();

        assertThat(account.status()).isEqualTo(AudienceAccountStatus.WITHDRAWN);
        assertThat(account.withdrawnAt()).contains(NOW);
        assertThat(account.consentRecords()).isEmpty();
        assertThat(account.passwordHash()).isEmpty();
        assertThatThrownBy(account::personalInformation).isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("이용 정지 중에 탈퇴하면 그 번호를 차단한다")
    void suspendedAccountLeavesBlockedNumber() {
        AudienceAccount account = AudienceAccountFixtures.activeAccount();
        PhoneNumber phoneNumber = account.personalInformation().phoneNumber();
        account.suspend("반복되는 허위 신고", NOW);

        assertThat(account.withdraw(NOW)).contains(phoneNumber);
    }

    @Test
    @DisplayName("이미 탈퇴한 계정은 다시 탈퇴할 수 없다")
    void cannotWithdrawTwice() {
        AudienceAccount account = AudienceAccountFixtures.activeAccount();
        account.withdraw(NOW);

        assertThatThrownBy(() -> account.withdraw(NOW)).isInstanceOf(RuleViolationException.class)
                .extracting("errorCode").isEqualTo(AccountErrorCode.AUDIENCE_WITHDRAWN);
    }
}
