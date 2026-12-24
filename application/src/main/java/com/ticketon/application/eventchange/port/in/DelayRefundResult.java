package com.ticketon.application.eventchange.port.in;

/**
 * 공연 지연을 처리한 결과.
 *
 * @param tickets      환급한 티켓 장수
 * @param refundAmount 환급 합계(원)
 */
public record DelayRefundResult(int tickets, long refundAmount) {
}
