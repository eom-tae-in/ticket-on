package com.ticketon.application.booking.port.in;

import com.ticketon.domain.booking.BookingErrorCode;
import com.ticketon.domain.error.ConflictException;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.error.RuleViolationException;

/**
 * 정가로 진행하지 않기 — 들어오는 포트. 조기예매가 방금 마감된 티켓을 놓는다([좌석 취소]). 조기예매를 받은 티켓은 그대로 남는다. 묻고 있지 않으면 그대로 둔다.
 * 근거: docs/05 "31번째 사람".
 */
public interface CancelUnconfirmedTicketsUseCase {

    /**
     * @throws NotFoundException      없거나 다른 관객의 선점이면({@link BookingErrorCode#SEAT_HOLD_NOT_FOUND})
     * @throws ConflictException      다른 화면에서 새로 골라 풀렸으면({@link BookingErrorCode#SEAT_HOLD_REPLACED})
     * @throws RuleViolationException 시간이 끝났거나({@link BookingErrorCode#SEAT_HOLD_EXPIRED}) 결제창을 열었으면
     *                                ({@link BookingErrorCode#SEAT_HOLD_IN_PAYMENT})
     */
    SeatHoldResult cancel(CancelUnconfirmedTicketsCommand command);
}
