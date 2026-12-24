package com.ticketon.application.admin.port.in;

import com.ticketon.domain.account.AccountRef;

/** 차단 목록(docs/13 "차단 목록") — 새 이메일로 오는 신청은 막지 못하므로, 심사할 때 이름과 연락처를 보고 거른다. */
public interface ManageBlockListUseCase {

    BlockListResult get(AccountRef admin);

    /**
     * 잘못 차단한 사람을 푼다.
     *
     * @throws com.ticketon.domain.error.NotFoundException 없거나 이미 푼 차단이면
     */
    void liftStaffBlock(AccountRef admin, long blockId);
}
