package com.ticketon.application.booking.port.in;

/** 묶음권에서 출연자가 바뀐 하루를 포기하고 그날 몫과 배상을 받는다(docs/04 "묶음권은 바뀐 날만 포기합니다"). 나머지 날은 그대로 들어간다. */
public interface ForfeitBundleDayUseCase {

    /**
     * @throws com.ticketon.domain.error.NotFoundException         없는 티켓이면
     * @throws com.ticketon.domain.error.PermissionDeniedException 산 사람이 아니면
     * @throws com.ticketon.domain.error.RuleViolationException    포기할 수 없는 날이면
     */
    void forfeit(ForfeitBundleDayCommand command);
}
