package com.ticketon.application.admin.port.in;

import com.ticketon.domain.account.AccountRef;
import java.util.Objects;

/**
 * 불가항력 확인 화면 입력.
 *
 * @param admin          로그인한 관리자
 * @param cancellationId 주최자 취소 이력 id
 */
public record GetForceMajeureReviewQuery(AccountRef admin, long cancellationId) {

    public GetForceMajeureReviewQuery {
        Objects.requireNonNull(admin, "admin");
    }
}
