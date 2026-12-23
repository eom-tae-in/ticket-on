package com.ticketon.application.booking.port.in;

import com.ticketon.domain.booking.BookingErrorCode;
import com.ticketon.domain.error.ConflictException;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.error.RuleViolationException;

/**
 * 좌석 하나 놓기 — 들어오는 포트. 다시 누르면 풀린다. 잡지 않은 좌석이면 그대로 둔다.
 */
public interface ReleaseSeatUseCase {

    /**
     * @throws NotFoundException      없거나 다른 관객의 선점이면({@link BookingErrorCode#SEAT_HOLD_NOT_FOUND})
     * @throws ConflictException      다른 화면에서 새로 골라 풀렸으면({@link BookingErrorCode#SEAT_HOLD_REPLACED})
     * @throws RuleViolationException 시간이 끝났으면({@link BookingErrorCode#SEAT_HOLD_EXPIRED})
     */
    SeatHoldResult release(ReleaseSeatCommand command);
}
