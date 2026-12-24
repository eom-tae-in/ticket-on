package com.ticketon.application.booking.port.in;

import com.ticketon.domain.booking.BookingErrorCode;
import com.ticketon.domain.error.NotFoundException;

/** 결제 · 환불 내역 조회 — 들어오는 포트. 예매 건 하나에서 돈이 움직일 때마다 한 줄이다. "영수증"이라 부르지 않는다(docs/08). */
public interface GetPaymentHistoryUseCase {

    /** @throws NotFoundException 없거나 다른 관객의 것이거나 결제를 마치지 않았으면({@link BookingErrorCode#BOOKING_NOT_FOUND}) */
    PaymentHistoryResult get(OwnBookingQuery query);
}
