package com.ticketon.application.eventchange.port.in;

/**
 * 회차 취소 — 들어오는 포트. 소유자만, 그 회차가 시작하기 전까지 한다(docs/04 "회차 취소"). 관객을 다른 회차로 옮기지 않고 모두 환불한다.
 */
public interface CancelSessionUseCase {

    /** 취소하기 전에 보는 숫자. 거절은 {@link #cancel}과 같다. */
    SessionCancellationImpactResult preview(EventSessionQuery query);

    /**
     * 환불과 알림은 저장이 끝난 뒤 이어서 나간다.
     *
     * @throws com.ticketon.domain.error.PermissionDeniedException 소유자가 아니면
     * @throws com.ticketon.domain.error.NotFoundException         없는 행사 · 회차면
     * @throws com.ticketon.domain.error.RuleViolationException    이미 시작했거나 취소한 회차면, 행사명이 다르면, 불가항력인데 까닭이 없으면
     */
    CancellationResult cancel(CancelSessionCommand command);
}
