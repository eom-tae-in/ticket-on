package com.ticketon.application.admin.port.in;

import com.ticketon.domain.account.AccountRef;
import java.util.Objects;

/**
 * 불가항력 확인 입력.
 *
 * @param admin          확인하는 관리자
 * @param cancellationId 주최자 취소 이력 id
 * @param forceMajeure   불가항력으로 인정하면 true(배상 면제), 아니면 false(배상 지급)
 */
public record DecideForceMajeureCommand(AccountRef admin, long cancellationId, boolean forceMajeure) {

    public DecideForceMajeureCommand {
        Objects.requireNonNull(admin, "admin");
    }
}
