package com.ticketon.application.eventchange.port.in;

import java.time.Instant;

/**
 * 관리자가 주최자 대신 하는 공연 지연 처리(docs/08 "공연 지연" — 주최자가 안 하면). 기한과 대상은 {@link HandlePerformanceDelayUseCase}와 같다. 권한,
 * 조작 기록, 주최자에게 알리는 일은 관리자 쪽이 맡고, 그 트랜잭션 안에서 부른다.
 */
public interface HandlePerformanceDelayOnBehalfUseCase {

    DelayImpactResult previewOnBehalf(long eventId, long sessionId);

    DelayRefundResult handleOnBehalf(long eventId, long sessionId, Instant actualStart);
}
