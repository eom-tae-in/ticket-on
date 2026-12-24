package com.ticketon.application.booking.port.in;

/**
 * 결제창을 여는 데 필요한 값.
 *
 * @param bookingNumber 예매번호 — 결제창에 주문 id로 넘긴다
 * @param amount        결제할 금액(원)
 * @param orderName     주문명
 * @param secondsLeft   결제 시간이 끝날 때까지 남은 시간(초)
 */
public record RequestBookingResult(String bookingNumber, long amount, String orderName, long secondsLeft) {
}
