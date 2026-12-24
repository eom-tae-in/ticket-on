package com.ticketon.application.invitation.port.in;

/** 초대권 링크 다시 보내기 — 링크를 잃어버린 사람에게(docs/09 "초대권은 예매 내역에 나오지 않습니다"). 앞으로의 알림도 이 수단으로 간다. */
public interface ResendInvitationUseCase {

    /**
     * @throws com.ticketon.domain.error.PermissionDeniedException 그 주최자의 운영진이 아니거나 주최자가 활동 중이 아니면
     * @throws com.ticketon.domain.error.NotFoundException         없거나 다른 행사의 초대권이면
     * @throws com.ticketon.domain.error.RuleViolationException    모두 회수한 초대권이면, 고른 수단의 연락처가 없으면
     */
    void resend(ResendInvitationCommand command);
}
