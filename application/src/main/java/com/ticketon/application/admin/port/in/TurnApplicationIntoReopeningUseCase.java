package com.ticketon.application.admin.port.in;

import com.ticketon.domain.account.AccountRef;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.error.RuleViolationException;

/**
 * 새 주최자 신청을 닫힌 주최자의 다시 열기 신청으로 돌리기 — 들어오는 포트. 닫고 새로 신청해 취소 이력을 지우는 것을 막는다(docs/01 "닫힌 주최자를
 * 다시 열 때"). 심사는 이어서 한다.
 */
public interface TurnApplicationIntoReopeningUseCase {

    /**
     * @throws NotFoundException      없는 신청서거나 없는 주최자면
     * @throws RuleViolationException 이미 심사를 마쳤거나, 이미 다시 열기 신청이거나, 닫힌 주최자가 아니면
     */
    void turnIntoReopening(AccountRef reviewer, long applicationId, long closedOrganizerId);
}
