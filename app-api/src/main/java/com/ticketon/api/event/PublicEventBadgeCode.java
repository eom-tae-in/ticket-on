package com.ticketon.api.event;

import com.ticketon.application.event.query.PublicEventBadge;

/** 공개 목록 카드 배지의 API 이름 — 매진 임박 · 매진 · 판매 일시 중단. */
public enum PublicEventBadgeCode {

    ALMOST_SOLD_OUT,
    SOLD_OUT,
    SALES_PAUSED;

    static PublicEventBadgeCode from(PublicEventBadge badge) {
        return switch (badge) {
            case ALMOST_SOLD_OUT -> ALMOST_SOLD_OUT;
            case SOLD_OUT -> SOLD_OUT;
            case SALES_PAUSED -> SALES_PAUSED;
        };
    }
}
