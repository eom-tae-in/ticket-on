package com.ticketon.application.admin.port.in;

import com.ticketon.domain.account.AccountKind;
import com.ticketon.domain.account.AccountRef;
import java.util.Objects;
import java.util.Set;

/**
 * QR 재발행의 입력.
 *
 * @param admin     로그인한 관리자
 * @param requestId 신청 id
 * @param ticketIds 열쇠를 바꿀 티켓 — 신청한 것 가운데 하나 이상
 */
public record ReissueTicketQrCommand(AccountRef admin, long requestId, Set<Long> ticketIds) {

    public ReissueTicketQrCommand {
        Objects.requireNonNull(admin, "admin");
        if (admin.kind() != AccountKind.ADMIN) {
            throw new IllegalArgumentException("QR 재발행 신청은 관리자가 처리합니다: " + admin.principalName());
        }
        ticketIds = Set.copyOf(ticketIds);
    }
}
