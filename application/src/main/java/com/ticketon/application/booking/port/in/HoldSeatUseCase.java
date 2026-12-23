package com.ticketon.application.booking.port.in;

import com.ticketon.domain.booking.BookingErrorCode;
import com.ticketon.domain.error.ConflictException;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.error.RuleViolationException;

/**
 * 좌석 하나 잡기 — 들어오는 포트. 누르는 즉시 잠근다(docs/06 "언제부터 잠그나 — 좌석 클릭 즉시"). 조기예매 몫과 가격도 함께 잠근다. 이미 내가 잡은
 * 좌석이면 그대로 둔다.
 */
public interface HoldSeatUseCase {

    /**
     * @throws NotFoundException      없거나 다른 관객의 선점이면({@link BookingErrorCode#SEAT_HOLD_NOT_FOUND})
     * @throws ConflictException      다른 화면에서 새로 골라 풀렸으면({@link BookingErrorCode#SEAT_HOLD_REPLACED})
     * @throws RuleViolationException 시간이 끝났으면({@link BookingErrorCode#SEAT_HOLD_EXPIRED})
     *                                1회 선택 매수를 넘으면({@link BookingErrorCode#SEATS_PER_SELECTION_EXCEEDED}), 예매 자격 판정이 막으면
     */
    SeatHoldResult hold(HoldSeatCommand command);
}
