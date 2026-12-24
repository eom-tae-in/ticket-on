package com.ticketon.application.booking.port.in;

import com.ticketon.domain.booking.BookingPaymentStatus;

/**
 * 결제가 어디까지 왔는지.
 *
 * @param bookingId        예매 건 id. 변경이면 바꾼 예매 건
 * @param holdId           선점 id — 다시 결제할 때 쓴다
 * @param publicAddress    행사 공개 주소 — 좌석 선택부터 다시 할 때 쓴다
 * @param status           결제 상태
 * @param refundedForError 승인은 났는데 자리를 확정하지 못해 전액 환불했는지
 * @param failureMessage   결제가 끝나지 않은 까닭. 실패가 아니면 null
 * @param seatsHeld        아직 자리를 잡고 있는지 — 실패했을 때 다시 결제할 수 있는지다
 * @param secondsLeft      남은 시간(초). 자리를 잡고 있지 않으면 0
 * @param change           변경의 새 결제인지
 */
public record BookingPaymentResult(long bookingId, long holdId, String publicAddress, BookingPaymentStatus status, boolean refundedForError,
        String failureMessage, boolean seatsHeld, long secondsLeft, boolean change) {
}
