package com.ticketon.application.account.port.in;

import com.ticketon.domain.account.AccountKind;
import com.ticketon.domain.account.AccountRef;
import java.util.Objects;

/** @param account 탈퇴하는 관객 — 로그인한 관객(AUDIENCE) 주체 */
public record WithdrawAudienceAccountCommand(AccountRef account) {

    public WithdrawAudienceAccountCommand {
        Objects.requireNonNull(account, "account");
        if (account.kind() != AccountKind.AUDIENCE) {
            throw new IllegalArgumentException("관객만 이 탈퇴를 합니다: " + account.principalName());
        }
    }
}
