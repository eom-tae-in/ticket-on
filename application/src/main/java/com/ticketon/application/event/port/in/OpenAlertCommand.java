package com.ticketon.application.event.port.in;

import com.ticketon.domain.account.AccountKind;
import com.ticketon.domain.account.AccountRef;
import com.ticketon.domain.event.EventPublicAddress;
import com.ticketon.domain.event.EventViewingPass;
import java.util.Objects;

/**
 * 한 행사의 오픈 알림을 신청 · 해제 · 확인하는 명령.
 *
 * @param viewingPass 암호 보호 행사의 열람 허용. 없으면 null
 */
public record OpenAlertCommand(AccountRef account, EventPublicAddress publicAddress, EventViewingPass viewingPass) {

    public OpenAlertCommand {
        Objects.requireNonNull(account, "account");
        Objects.requireNonNull(publicAddress, "publicAddress");
        if (account.kind() != AccountKind.AUDIENCE) {
            throw new IllegalArgumentException("관객 계정만 오픈 알림을 신청합니다: " + account.principalName());
        }
    }
}
