package com.ticketon.application.booking.port.in;

import com.ticketon.domain.booking.BookingErrorCode;
import com.ticketon.domain.error.ConflictException;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.pricing.PricingErrorCode;

/**
 * 결제 화면 조회 — 들어오는 포트. 고른 자리와 가격, 예매자 정보, 받아야 하는 확인을 읽는다. 쿠폰 코드를 넣으면 그 쿠폰을 썼을 때의 가격이다 — 조기예매와
 * 쿠폰 가운데 티켓마다 유리한 하나를 고른다.
 */
public interface GetBookingFormUseCase {

    /**
     * @throws NotFoundException      없거나 다른 관객의 선점이면({@link BookingErrorCode#SEAT_HOLD_NOT_FOUND})
     * @throws ConflictException      다른 화면에서 새로 골라 풀렸으면({@link BookingErrorCode#SEAT_HOLD_REPLACED})
     * @throws RuleViolationException 시간이 끝났거나({@link BookingErrorCode#SEAT_HOLD_EXPIRED}), 고른 것이 없거나
     *                                ({@link BookingErrorCode#SEAT_HOLD_EMPTY}), 정가 확인을 기다리거나
     *                                ({@link BookingErrorCode#REGULAR_PRICE_NOT_CONFIRMED}), 쓸 수 없는 쿠폰이면
     *                                ({@link PricingErrorCode#COUPON_NOT_USABLE_FOR_EVENT} 등)
     */
    BookingFormResult get(GetBookingFormQuery query);
}
