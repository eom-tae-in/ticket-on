package com.ticketon.application.eventchange.port.in;

import com.ticketon.domain.event.EventStatus;

/**
 * 취소한 결과.
 *
 * @param eventStatus       그 뒤의 행사 상태
 * @param tickets           환불한 예매 티켓 장수
 * @param refundAmount      환불 합계(원)
 * @param compensation      배상 합계(원)
 * @param compensationHeld  배상을 관리자 확인까지 보류했는지
 */
public record CancellationResult(EventStatus eventStatus, int tickets, long refundAmount, long compensation, boolean compensationHeld) {
}
