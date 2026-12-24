package com.ticketon.application.invitation.port.in;

/** 초대에 쓸 수 있는 자리 보기 — 발권 화면이 고를 수 있는 좌석과 남은 수를 보인다. 운영진 누구나 본다. */
public interface GetInvitablePlacesUseCase {

    /**
     * @throws com.ticketon.domain.error.PermissionDeniedException 그 주최자의 운영진이 아니거나 주최자가 활동 중이 아니면
     * @throws com.ticketon.domain.error.NotFoundException         없거나 다른 주최자의 행사, 행사에 없는 회차면
     * @throws com.ticketon.domain.error.RuleViolationException    끝났거나 취소된 회차면, 같은 날짜의 회차가 둘이면
     */
    InvitablePlacesResult get(GetInvitablePlacesQuery query);
}
