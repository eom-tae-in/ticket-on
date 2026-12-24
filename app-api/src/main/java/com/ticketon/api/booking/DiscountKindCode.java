package com.ticketon.api.booking;

import com.ticketon.domain.pricing.DiscountKind;

/** 티켓에 적용된 할인의 API 이름. */
public enum DiscountKindCode {

    /** 할인 없음 — 정가. */
    NONE,

    /** 조기예매. */
    EARLY_BIRD,

    /** 쿠폰. */
    COUPON;

    static DiscountKindCode from(DiscountKind kind) {
        return switch (kind) {
            case NONE -> NONE;
            case EARLY_BIRD -> EARLY_BIRD;
            case COUPON -> COUPON;
        };
    }
}
