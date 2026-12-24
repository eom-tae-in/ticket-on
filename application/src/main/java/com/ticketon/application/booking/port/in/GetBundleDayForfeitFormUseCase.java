package com.ticketon.application.booking.port.in;

/** 묶음권에서 출연자가 바뀐 날을 포기하는 화면(docs/04 "묶음권은 바뀐 날만 포기합니다"). */
public interface GetBundleDayForfeitFormUseCase {

    /**
     * @throws com.ticketon.domain.error.NotFoundException         없는 티켓이면
     * @throws com.ticketon.domain.error.PermissionDeniedException 산 사람이 아니면
     */
    BundleDayForfeitFormResult get(GetBundleDayForfeitFormQuery query);
}
