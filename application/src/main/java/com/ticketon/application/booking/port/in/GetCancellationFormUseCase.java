package com.ticketon.application.booking.port.in;

import com.ticketon.domain.booking.BookingErrorCode;
import com.ticketon.domain.error.NotFoundException;

/** 예매 취소 화면 — 들어오는 포트. <b>취소하기 전에 환불액을 먼저 보인다</b>(docs/08 "관객이 직접, 자동 환불"). 같은 행사의 예매 건을 모두 담는다. */
public interface GetCancellationFormUseCase {

    /** @throws NotFoundException 이 행사에 취소되지 않은 티켓이 없으면({@link BookingErrorCode#BOOKING_NOT_FOUND}) */
    CancellationFormResult get(GetCancellationFormQuery query);
}
