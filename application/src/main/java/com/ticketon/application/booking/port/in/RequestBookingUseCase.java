package com.ticketon.application.booking.port.in;

import com.ticketon.domain.booking.BookingErrorCode;
import com.ticketon.domain.error.ConflictException;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.pricing.PricingErrorCode;

/**
 * 결제 요청 — 들어오는 포트. 결제창을 열기 전에 결제 대기 예매 건을 만들고 결제 타이머 7분을 연다(docs/06 "결제"). 실패하거나 창을 닫은 뒤 다시 부르면
 * 앞의 예매 건을 끝내고 새로 만든다. 그때 7분은 새로 돌지 않는다.
 */
public interface RequestBookingUseCase {

    /**
     * @throws NotFoundException      없거나 다른 관객의 선점이면({@link BookingErrorCode#SEAT_HOLD_NOT_FOUND})
     * @throws ConflictException      다른 화면에서 새로 골라 풀렸거나({@link BookingErrorCode#SEAT_HOLD_REPLACED}), 앞의 결제 결과를 아직 모르면
     *                                ({@link BookingErrorCode#PAYMENT_BEING_CONFIRMED})
     * @throws RuleViolationException 시간이 끝났거나, 고른 것이 없거나, 정가 확인을 기다리거나, 확인이 빠졌거나
     *                                ({@link BookingErrorCode#BOOKING_CONSENT_MISSING}), 쓸 수 없는 쿠폰이거나
     *                                ({@link PricingErrorCode#COUPON_NOT_USABLE_FOR_EVENT} 등), 그 사이 예매 자격을 잃었으면
     */
    RequestBookingResult request(RequestBookingCommand command);
}
