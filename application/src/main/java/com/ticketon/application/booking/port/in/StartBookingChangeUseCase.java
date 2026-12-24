package com.ticketon.application.booking.port.in;

import com.ticketon.domain.booking.BookingErrorCode;
import com.ticketon.domain.error.ConflictException;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.error.RuleViolationException;

/**
 * 변경할 자리 고르기 시작 — 들어오는 포트. 바꿀 티켓은 그대로 두고 새 자리를 잡을 선점을 연다(docs/08 "변경 중에는 기존 좌석을 유지합니다"). 그 뒤 좌석과
 * 매수를 고르는 일은 새 예매와 같다.
 */
public interface StartBookingChangeUseCase {

    /**
     * @throws NotFoundException      {@link GetBookingChangeFormUseCase}와 같다
     * @throws ConflictException      바꿀 티켓이 이미 취소됐거나 바뀌었으면({@link BookingErrorCode#CHANGE_CHOICE_OUTDATED})
     * @throws RuleViolationException 바꿀 수 없는 티켓이거나({@link BookingErrorCode#CHANGE_CLOSED},
     *                                {@link BookingErrorCode#BUNDLE_NOT_CHANGEABLE}), 판매가 멈췄거나
     *                                ({@link BookingErrorCode#CHANGE_SALES_PAUSED}), 옮길 회차를 예매할 수 없으면
     */
    SeatHoldResult start(StartBookingChangeCommand command);
}
