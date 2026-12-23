package com.ticketon.application.booking.port.in;

import com.ticketon.domain.booking.BookingErrorCode;
import com.ticketon.domain.error.ConflictException;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.error.RuleViolationException;

/**
 * 좌석(매수) 선택 화면 조회 — 들어오는 포트. 다른 관객이 고른 좌석을 반영하려고 화면이 되풀이해 부른다.
 */
public interface GetSeatSelectionUseCase {

    /**
     * @throws NotFoundException      없거나 다른 관객의 선점이면({@link BookingErrorCode#SEAT_HOLD_NOT_FOUND})
     * @throws ConflictException      다른 화면에서 새로 골라 풀렸으면({@link BookingErrorCode#SEAT_HOLD_REPLACED})
     * @throws RuleViolationException 시간이 끝났으면({@link BookingErrorCode#SEAT_HOLD_EXPIRED})
     */
    SeatSelectionResult get(GetSeatSelectionQuery query);
}
