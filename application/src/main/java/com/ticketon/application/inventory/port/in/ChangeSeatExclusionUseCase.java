package com.ticketon.application.inventory.port.in;

/** 판매 제외 좌석(지정형 관계자석) 정하기 · 풀기(docs/02 "판매 제외는 회차 단위입니다") — 고른 회차 또는 전 회차. 운영진 누구나 한다. */
public interface ChangeSeatExclusionUseCase {

    /**
     * 한 좌석 · 한 회차에서라도 막히면 아무것도 바꾸지 않는다. 모두 이미 그 값이면 아무것도 바뀌지 않는다.
     *
     * @return 바꾼 뒤의 회차별 관계자석
     * @throws com.ticketon.domain.error.PermissionDeniedException 그 주최자의 운영진이 아니거나 주최자가 활동 중이 아니면
     * @throws com.ticketon.domain.error.NotFoundException         없거나 다른 주최자의 행사, 행사에 없는 회차 · 좌석이면
     * @throws com.ticketon.domain.error.RuleViolationException    팔렸거나 예매 중이거나 초대권이 걸린 좌석이면, 고칠 수 없는 상태의 행사면, 정할
     *                                                             회차가 없거나 끝난 · 취소된 회차를 골랐으면
     */
    StaffSeatsResult change(ChangeSeatExclusionCommand command);
}
