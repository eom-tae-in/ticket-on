package com.ticketon.application.booking.port.in;

/**
 * 선점에 담긴 티켓 한 장.
 *
 * @param zoneId 구역
 * @param seatId 지정석이면 좌석. 아니면 null
 * @param regularPrice 정가(원)
 * @param price 지금 낼 가격(원) — 쿠폰을 넣기 전
 * @param awaitsRegularPriceConfirmation 정가로 진행할지 답을 기다리는지
 */
public record HeldTicketResult(long zoneId, Long seatId, long regularPrice, long price, boolean awaitsRegularPriceConfirmation) {
}
