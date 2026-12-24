package com.ticketon.application.eventchange.port.in;

import com.ticketon.application.organizer.port.in.ActingStaff;

/**
 * 행사 취소 — 들어오는 포트. 소유자만 하고, 아직 시작하지 않은 회차를 모두 취소한다. 이미 공연한 회차는 환불하지 않고 정상 정산한다(docs/04 "행사
 * 취소").
 */
public interface CancelEventUseCase {

    /** 취소하기 전에 보는 숫자. 거절은 {@link #cancel}과 같다. */
    EventCancellationImpactResult preview(ActingStaff actingStaff, long eventId);

    /**
     * 환불과 알림은 저장이 끝난 뒤 이어서 나간다.
     *
     * @throws com.ticketon.domain.error.PermissionDeniedException 소유자가 아니면
     * @throws com.ticketon.domain.error.NotFoundException         없는 행사면
     * @throws com.ticketon.domain.error.RuleViolationException    시작하지 않은 회차가 없으면, 행사명이 다르면, 불가항력인데 까닭이 없으면
     */
    CancellationResult cancel(CancelEventCommand command);
}
