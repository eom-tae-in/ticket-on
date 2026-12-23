package com.ticketon.application.event.port.in;

/**
 * 좌석 템플릿으로 시작하기 — 들어오는 포트. 위저드 3단계의 배치도 에디터에서 템플릿을 고르면 블록이 얹힌다(docs/02 "템플릿 우선"). 구역은 주최자가 칠한다.
 * 운영진 누구나 한다.
 */
public interface ApplySeatingTemplateUseCase {

    /**
     * @return 얹은 뒤의 도면 전체
     * @throws com.ticketon.domain.error.PermissionDeniedException 그 주최자의 운영진이 아니거나 주최자가 활동 중이 아니면
     * @throws com.ticketon.domain.error.NotFoundException         그 주최자의 행사가 없으면(EVENT_NOT_FOUND)
     * @throws com.ticketon.domain.error.RuleViolationException    지금 상태에서 도면을 고칠 수 없거나, 블록이 있는데 지우는 것을 확인하지 않았거나
     *                                                             (SEATING_TEMPLATE_REPLACES_BLOCKS), 템플릿의 블록 이름을 구역이 쓰고 있으면
     *                                                             (BLOCK_NAME_TAKEN_BY_ZONE)
     */
    FloorPlanResult apply(ApplySeatingTemplateCommand command);
}
