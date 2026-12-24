package com.ticketon.application.admin.port.in;

import com.ticketon.domain.account.AccountRef;
import com.ticketon.domain.error.NotFoundException;
import java.time.Instant;

/** 주최자가 이미 바꿔 관리자가 뒤에 확인하는 변경 — 처리 목록의 '주최자명 변경'과 '소유자 변경'. */
public interface GetChangeToConfirmUseCase {

    /** @throws NotFoundException 없는 이력이면({@code ORGANIZER_NAME_CHANGE_NOT_FOUND}) */
    ChangeToConfirm getNameChange(AccountRef admin, long organizerNameChangeId);

    /** @throws NotFoundException 없는 이력이면({@code OWNERSHIP_CHANGE_NOT_FOUND}) */
    ChangeToConfirm getOwnershipChange(AccountRef admin, long ownershipChangeId);

    /**
     * @param organizerName 지금 주최자명
     * @param before        바꾸기 전 이름 또는 넘긴 소유자의 닉네임
     * @param after         바꾼 이름 또는 받은 소유자의 닉네임
     * @param changedBy     바꾼 사람의 닉네임
     * @param confirmedAt   관리자가 확인한 일시. 확인 전이면 null
     */
    record ChangeToConfirm(long organizerId, String organizerName, String before, String after, String changedBy, Instant changedAt,
            Instant confirmedAt) {
    }
}
