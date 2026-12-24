package com.ticketon.application.inventory.port.in;

/** 회차별 관계자석 보기 — 배치도 에디터의 판매 제외 표시와 위저드 4단계의 관계자 확보 수. 운영진 누구나 본다. */
public interface GetStaffSeatsUseCase {

    /**
     * @throws com.ticketon.domain.error.PermissionDeniedException 그 주최자의 운영진이 아니거나 주최자가 활동 중이 아니면
     * @throws com.ticketon.domain.error.NotFoundException         없거나 지운 행사, 다른 주최자의 행사면
     */
    StaffSeatsResult get(GetStaffSeatsQuery query);
}
