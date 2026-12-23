package com.ticketon.application.booking.port.in;

import com.ticketon.domain.booking.BookingErrorCode;
import com.ticketon.domain.error.ConflictException;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.error.RuleViolationException;

/**
 * 수량형 매수 정하기 — 들어오는 포트. 묶음권이면 고른 회차마다 그만큼 잡는다. 0이면 모두 놓는다.
 */
public interface ChooseTicketQuantityUseCase {

    /**
     * @throws NotFoundException      없거나 다른 관객의 선점이면({@link BookingErrorCode#SEAT_HOLD_NOT_FOUND})
     * @throws ConflictException      다른 화면에서 새로 골라 풀렸으면({@link BookingErrorCode#SEAT_HOLD_REPLACED})
     * @throws RuleViolationException 시간이 끝났으면({@link BookingErrorCode#SEAT_HOLD_EXPIRED})
     *                                남은 자리가 모자라거나 1회 선택 매수를 넘으면, 예매 자격 판정이 막으면
     */
    SeatHoldResult choose(ChooseTicketQuantityCommand command);
}
