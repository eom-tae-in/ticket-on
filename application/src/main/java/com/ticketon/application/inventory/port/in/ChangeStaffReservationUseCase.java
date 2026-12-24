package com.ticketon.application.inventory.port.in;

/** 수량형 구역의 관계자 확보 수 정하기(docs/09 "관계자석 확보" — "관계자용 10석 확보") — 고른 회차 또는 전 회차. 운영진 누구나 한다. */
public interface ChangeStaffReservationUseCase {

    /**
     * 한 회차에서라도 막히면 아무것도 바꾸지 않는다. 모두 이미 그 수면 아무것도 바뀌지 않는다.
     *
     * @return 바꾼 뒤의 회차별 관계자석
     * @throws com.ticketon.domain.error.PermissionDeniedException 그 주최자의 운영진이 아니거나 주최자가 활동 중이 아니면
     * @throws com.ticketon.domain.error.NotFoundException         없거나 다른 주최자의 행사, 행사에 없는 회차, 수량형 재고가 없는 구역이면
     * @throws com.ticketon.domain.error.RuleViolationException    발권한 초대권 수보다 줄이거나 남은 자리보다 늘리면, 고칠 수 없는 상태의 행사면,
     *                                                             정할 회차가 없거나 끝난 · 취소된 회차를 골랐으면
     */
    StaffSeatsResult change(ChangeStaffReservationCommand command);
}
