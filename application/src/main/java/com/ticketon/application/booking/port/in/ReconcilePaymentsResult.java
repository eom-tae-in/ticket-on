package com.ticketon.application.booking.port.in;

/**
 * 결제 맞추기 결과.
 *
 * @param settledCount 결과가 정해진 결제 수
 * @param waitingCount 아직 결과를 모르는 결제 수
 */
public record ReconcilePaymentsResult(int settledCount, int waitingCount) {
}
