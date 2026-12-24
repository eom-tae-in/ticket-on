package com.ticketon.application.invitation.port.in;

/** 직접 알려야 할 초대권을 알렸다고 한다 — 목록에서 빠진다. 운영진 누구나 한다. */
public interface ConfirmDirectNoticeUseCase {

    /**
     * 이미 알린 것이면 그대로 둔다.
     *
     * @throws com.ticketon.domain.error.PermissionDeniedException 그 주최자의 운영진이 아니거나 주최자가 활동 중이 아니면
     * @throws com.ticketon.domain.error.NotFoundException         없거나 다른 행사의 기록이면
     */
    void confirm(ConfirmDirectNoticeCommand command);
}
