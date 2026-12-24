package com.ticketon.application.settlement.port.in;

import com.ticketon.application.organizer.port.in.ActingStaff;
import com.ticketon.domain.error.PermissionDeniedException;
import com.ticketon.domain.error.RuleViolationException;

/**
 * 주최자 닫기 — 들어오는 포트, 소유자만(docs/01 "탈퇴와 주최자 닫기").
 * <p>
 * 닫으면 운영진 전원의 소속이 끝나고 새 행사를 열 수 없다. 주최자와 지난 행사는 '닫힘'으로 남는다. 운영자에게는 운영진에서 빠졌다는 메일이 간다.
 */
public interface CloseOrganizerUseCase {

    /**
     * 지금 닫을 수 있는지와, 못 닫게 하는 것.
     *
     * @throws PermissionDeniedException 소유자가 아니거나 주최자가 활동 중이 아니면
     */
    OrganizerClosingResult getClosing(ActingStaff actingStaff);

    /**
     * @throws PermissionDeniedException 소유자가 아니거나 주최자가 활동 중이 아니면
     * @throws RuleViolationException    정산이 끝나지 않은 행사나 미수금이 있으면
     */
    void close(ActingStaff actingStaff);
}
