package com.ticketon.application.booking.port.in;

/**
 * 선점 만료 정리 결과.
 *
 * @param expiredCount 이번에 정리한 선점 수
 */
public record ExpireSeatHoldsResult(int expiredCount) {
}
