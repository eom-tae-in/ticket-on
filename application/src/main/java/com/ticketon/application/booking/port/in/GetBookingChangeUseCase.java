package com.ticketon.application.booking.port.in;

import com.ticketon.domain.booking.BookingErrorCode;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.error.RuleViolationException;

/** 변경 확정 화면 — 들어오는 포트. 환불과 새 결제를 그대로 보인다(docs/08 "화면에 계산을 그대로 보여줍니다"). */
public interface GetBookingChangeUseCase {

    /**
     * @throws NotFoundException      없거나 다른 관객의 선점이거나 변경하려고 잡은 선점이 아니면({@link BookingErrorCode#SEAT_HOLD_NOT_FOUND})
     * @throws RuleViolationException 시간이 끝났거나 바꿀 장수만큼 고르지 않았으면({@link BookingErrorCode#CHANGE_TICKET_COUNT_DIFFERS})
     */
    BookingChangeResult get(GetSeatHoldQuery query);
}
