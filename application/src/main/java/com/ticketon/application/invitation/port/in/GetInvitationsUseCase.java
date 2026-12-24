package com.ticketon.application.invitation.port.in;

/** 주최 관리의 초대권 목록(docs/09 "초대권은 예매 내역에 나오지 않습니다"). 운영진 누구나 본다. */
public interface GetInvitationsUseCase {

    /**
     * @throws com.ticketon.domain.error.PermissionDeniedException 그 주최자의 운영진이 아니거나 주최자가 활동 중이 아니면
     * @throws com.ticketon.domain.error.NotFoundException         없거나 다른 주최자의 행사면
     */
    InvitationListResult get(GetInvitationsQuery query);
}
