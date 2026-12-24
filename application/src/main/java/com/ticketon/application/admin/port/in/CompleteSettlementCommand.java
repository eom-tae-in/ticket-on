package com.ticketon.application.admin.port.in;

import com.ticketon.domain.account.AccountRef;
import java.util.Objects;

/**
 * 정산 완료.
 *
 * @param admin         관리자
 * @param eventId       행사
 * @param seenBalance   관리자가 화면에서 보고 보낸 정산액(원). 음수일 수 있다
 * @param accountNumber 관리자가 화면에서 보고 보낸 계좌번호
 */
public record CompleteSettlementCommand(AccountRef admin, long eventId, long seenBalance, String accountNumber) {

    public CompleteSettlementCommand {
        Objects.requireNonNull(admin, "admin");
        Objects.requireNonNull(accountNumber, "accountNumber");
    }
}
