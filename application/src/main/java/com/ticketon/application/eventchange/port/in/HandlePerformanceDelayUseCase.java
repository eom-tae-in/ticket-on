package com.ticketon.application.eventchange.port.in;

/**
 * 공연 지연 처리 — 들어오는 포트. 소유자만, 회차가 시작한 뒤 행사 종료 30일까지 한 번 한다(docs/08 "공연 지연"). 그 회차에 입장한 티켓마다 입장료의
 * 10%를 돌려주고 티켓은 그대로 둔다.
 */
public interface HandlePerformanceDelayUseCase {

    /** 처리하기 전에 보는 대상과 금액. 거절은 {@link #handle}과 같다. */
    DelayImpactResult preview(EventSessionQuery query);

    /**
     * 환불과 알림은 저장이 끝난 뒤 이어서 나간다.
     *
     * @throws com.ticketon.domain.error.PermissionDeniedException 소유자가 아니면
     * @throws com.ticketon.domain.error.NotFoundException         없는 행사 · 회차면
     * @throws com.ticketon.domain.error.RuleViolationException    30분보다 덜 늦었거나, 이미 처리했거나, 입장한 티켓이 없거나, 처리할 수 있는 때가 아니면
     */
    DelayRefundResult handle(HandlePerformanceDelayCommand command);
}
