package com.ticketon.application.booking.port.in;

import com.ticketon.domain.booking.BookingErrorCode;
import com.ticketon.domain.error.ConflictException;
import com.ticketon.domain.error.RuleViolationException;

/**
 * 관객이 직접 취소하고 바로 환불받는다 — 들어오는 포트(docs/08 "관객이 직접, 자동 환불"). 판매가 중단된 동안에도, 이용 정지된 계정도 취소할 수 있다.
 */
public interface CancelTicketsUseCase {

    /**
     * 고른 티켓을 모두 취소한다. 하나라도 취소할 수 없으면 아무것도 취소하지 않는다.
     *
     * @throws RuleViolationException 취소할 수 없는 티켓이 있으면({@link BookingErrorCode#CANCELLATION_CLOSED},
     *                                {@link BookingErrorCode#CANCELLATION_AFTER_ENTRY})
     * @throws ConflictException      고른 티켓이 이미 취소됐거나({@link BookingErrorCode#CANCELLATION_CHOICE_OUTDATED}), 환불액이 화면과 다르면
     *                                ({@link BookingErrorCode#CANCELLATION_REFUND_CHANGED})
     */
    CancelTicketsResult cancel(CancelTicketsCommand command);
}
