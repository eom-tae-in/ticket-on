package com.ticketon.application.eventchange.port.in;

/**
 * 공연 중단 처리 — 들어오는 포트. 소유자만, 회차가 시작한 뒤부터 그 행사의 정산이 끝나기 전까지 한다. 예정 시간의 절반 이하만 하고 멈췄으면 그 회차의
 * 유효한 티켓을 입장했는지와 상관없이 모두 환불한다(docs/08 "공연 중단").
 */
public interface InterruptPerformanceUseCase {

    /** 처리하기 전에 보는 숫자. 멈춘 시각을 보는 것 말고는 거절이 {@link #interrupt}와 같다. */
    InterruptionImpactResult preview(EventSessionQuery query);

    /**
     * 환불과 알림은 저장이 끝난 뒤 이어서 나간다.
     *
     * @throws com.ticketon.domain.error.PermissionDeniedException 소유자가 아니면
     * @throws com.ticketon.domain.error.NotFoundException         없는 행사 · 회차면
     * @throws com.ticketon.domain.error.RuleViolationException    시작 전이거나, 정산이 끝났거나, 취소했거나 이미 처리한 회차거나, 절반을 넘게
     *                                                             공연했으면
     */
    CancellationResult interrupt(InterruptPerformanceCommand command);
}
