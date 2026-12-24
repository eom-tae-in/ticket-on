package com.ticketon.application.admin.port.in;

import com.ticketon.domain.account.AccountKind;
import com.ticketon.domain.account.AccountRef;
import com.ticketon.domain.organizer.RejectionReason;
import java.util.Objects;

/**
 * QR 재발행 반려의 입력.
 *
 * @param admin     로그인한 관리자
 * @param requestId 신청 id
 * @param reason    반려 사유 — 관객에게 메일로 그대로 전달된다
 */
public record RejectQrReissueCommand(AccountRef admin, long requestId, RejectionReason reason) {

    public RejectQrReissueCommand {
        Objects.requireNonNull(admin, "admin");
        if (admin.kind() != AccountKind.ADMIN) {
            throw new IllegalArgumentException("QR 재발행 신청은 관리자가 처리합니다: " + admin.principalName());
        }
        Objects.requireNonNull(reason, "reason");
    }
}
