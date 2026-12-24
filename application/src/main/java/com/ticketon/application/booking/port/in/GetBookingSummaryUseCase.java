package com.ticketon.application.booking.port.in;

import com.ticketon.domain.booking.BookingErrorCode;
import com.ticketon.domain.error.NotFoundException;

/** 예매 완료 화면 조회 — 들어오는 포트. */
public interface GetBookingSummaryUseCase {

    /** @throws NotFoundException 없거나 다른 관객의 것이거나 결제를 마치지 않았으면({@link BookingErrorCode#BOOKING_NOT_FOUND}) */
    BookingSummaryResult get(OwnBookingQuery query);
}
