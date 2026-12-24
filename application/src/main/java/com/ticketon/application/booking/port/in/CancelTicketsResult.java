package com.ticketon.application.booking.port.in;

import java.util.List;

/**
 * 취소한 결과.
 *
 * @param bookings 취소한 예매 건 — 환불은 건별로 나간다
 */
public record CancelTicketsResult(List<CancelledBooking> bookings) {

    /**
     * 예매 건 하나에서 취소한 것.
     *
     * @param bookingId     예매 건 id
     * @param bookingNumber 보이는 예매번호
     * @param ticketCount   취소한 매수
     * @param refundAmount  환불액(원)
     */
    public record CancelledBooking(long bookingId, String bookingNumber, int ticketCount, long refundAmount) {
    }
}
