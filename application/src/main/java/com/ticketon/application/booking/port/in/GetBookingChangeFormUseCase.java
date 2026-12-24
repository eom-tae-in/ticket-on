package com.ticketon.application.booking.port.in;

import com.ticketon.domain.booking.BookingErrorCode;
import com.ticketon.domain.error.NotFoundException;

/** 예매 변경의 첫 화면 — 들어오는 포트. 바꿀 티켓과 옮길 회차를 고른다(docs/08 "부분 변경과 여러 장 동시 변경"). */
public interface GetBookingChangeFormUseCase {

    /** @throws NotFoundException 없거나 다른 관객의 것이거나 결제를 마치지 않은 예매 건이면({@link BookingErrorCode#BOOKING_NOT_FOUND}) */
    BookingChangeFormResult get(OwnBookingQuery query);
}
