package com.ticketon.application.invitation.port.in;

import java.util.List;

/** 초대권 발권(docs/09) — 결제 없이 자리를 잡고 티켓을 만들고, 문자 · 이메일을 골랐으면 링크를 보낸다. 운영진 누구나 한다. */
public interface IssueInvitationsUseCase {

    /**
     * 자리 하나라도 쓸 수 없으면 아무것도 발권하지 않는다.
     *
     * @return 발권한 초대권 — 개별이면 받는 사람마다 하나, 단체면 하나
     * @throws com.ticketon.domain.error.PermissionDeniedException 그 주최자의 운영진이 아니거나 주최자가 활동 중이 아니면
     * @throws com.ticketon.domain.error.NotFoundException         없거나 다른 주최자의 행사, 행사에 없는 회차 · 구역 · 좌석이면
     * @throws com.ticketon.domain.error.RuleViolationException    작성 중인 행사면, 판매 대기인데 확인하지 않았으면, 끝나거나 취소된 회차면, 쓸 수
     *                                                             없는 좌석이거나 관계자석이 모자라면, 고른 수단의 연락처가 없으면
     */
    List<IssuedInvitationResult> issue(IssueInvitationsCommand command);
}
