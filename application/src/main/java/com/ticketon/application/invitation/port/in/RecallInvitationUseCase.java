package com.ticketon.application.invitation.port.in;

/** 초대권 회수 — 전체 또는 고른 자리만(docs/09 "발권 후"). 그 티켓은 무효가 되고 자리는 걸기 전 상태로 돌아간다. 운영진 누구나 한다. */
public interface RecallInvitationUseCase {

    /**
     * @throws com.ticketon.domain.error.PermissionDeniedException 그 주최자의 운영진이 아니거나 주최자가 활동 중이 아니면
     * @throws com.ticketon.domain.error.NotFoundException         없거나 다른 행사의 초대권, 그 초대권에 없는 티켓이면
     * @throws com.ticketon.domain.error.RuleViolationException    이미 회수했거나 회차가 끝났으면
     */
    void recall(RecallInvitationCommand command);
}
