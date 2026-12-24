package com.ticketon.application.admin.port.in;

import com.ticketon.domain.account.AccountKind;
import com.ticketon.domain.account.AccountRef;
import java.util.Objects;

/**
 * QR 재발행 처리 화면의 입력.
 *
 * @param admin     로그인한 관리자
 * @param requestId 신청 id
 */
public record GetQrReissueRequestQuery(AccountRef admin, long requestId) {

    public GetQrReissueRequestQuery {
        Objects.requireNonNull(admin, "admin");
        if (admin.kind() != AccountKind.ADMIN) {
            throw new IllegalArgumentException("QR 재발행 신청은 관리자가 처리합니다: " + admin.principalName());
        }
    }
}
