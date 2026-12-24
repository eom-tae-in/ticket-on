package com.ticketon.application.booking.service;

import com.ticketon.application.pricing.port.out.CouponRepository;
import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.pricing.Coupon;
import com.ticketon.domain.pricing.CouponCode;
import com.ticketon.domain.pricing.PricingErrorCode;
import java.time.Instant;
import java.util.Optional;
import org.springframework.stereotype.Component;

/** 관객이 적은 쿠폰 코드로 지금 쓸 수 있는 쿠폰을 찾는다(docs/05 "잘못된 코드"). 쓰지는 않는다. */
@Component
class CouponEntry {

    private final CouponRepository couponRepository;

    CouponEntry(CouponRepository couponRepository) {
        this.couponRepository = couponRepository;
    }

    /**
     * @param input 적은 코드. 비었으면 쿠폰을 쓰지 않는다
     * @throws RuleViolationException 쓸 수 없으면({@link PricingErrorCode#COUPON_NOT_USABLE_FOR_EVENT},
     *                                {@link PricingErrorCode#COUPON_USES_EXHAUSTED}, {@link PricingErrorCode#COUPON_ALREADY_USED})
     */
    Optional<Coupon> find(long eventId, long audienceAccountId, String input, Instant now) {
        if (input == null || input.isBlank()) {
            return Optional.empty();
        }
        Coupon coupon = Coupon.requireUsableIn(eventId,
                CouponCode.parseInput(input).flatMap(code -> couponRepository.findByCode(eventId, code)), now);
        coupon.checkAvailableTo(couponRepository.isUsedBy(coupon.id().orElseThrow(), audienceAccountId));
        return Optional.of(coupon);
    }
}
