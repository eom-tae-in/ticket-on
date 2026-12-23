package com.ticketon.application.booking.port.in;

import com.ticketon.domain.booking.BookingErrorCode;
import com.ticketon.domain.error.ConflictException;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.error.RuleViolationException;

/**
 * 선점 조회 — 들어오는 포트. 고른 것과 남은 시간을 다시 읽는다.
 */
public interface GetSeatHoldUseCase {

    /**
     * @throws NotFoundException      없거나 다른 관객의 선점이면({@link BookingErrorCode#SEAT_HOLD_NOT_FOUND})
     * @throws ConflictException      다른 화면에서 새로 골라 풀렸으면({@link BookingErrorCode#SEAT_HOLD_REPLACED})
     * @throws RuleViolationException 시간이 끝났으면({@link BookingErrorCode#SEAT_HOLD_EXPIRED})
     */
    SeatHoldResult get(GetSeatHoldQuery query);
}
