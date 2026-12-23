package com.ticketon.application.booking.port.in;

import com.ticketon.domain.booking.BookingErrorCode;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.error.RuleViolationException;

/**
 * 선점 시작 — 들어오는 포트. 좌석(매수) 선택 화면에 들어온 순간 부른다. 10분이 돈다(docs/06 "타이머 두 개"). 같은 회차로 다시 들어오면 고른
 * 좌석과 남은 시간을 이어 쓰고, 다른 회차를 고르면 앞의 선점을 푼다(docs/99 E "좌석 선점").
 */
public interface StartSeatHoldUseCase {

    /**
     * @throws NotFoundException      없는 행사 · 회차 · 묶음권이면
     * @throws RuleViolationException 예매 자격 판정이 막으면(판매 중 아님 · 마감 · 연령 제한 등), 결제창을 연 선점이 있으면
     *                                ({@link BookingErrorCode#SEAT_HOLD_IN_PAYMENT})
     */
    SeatHoldResult start(StartSeatHoldCommand command);
}
