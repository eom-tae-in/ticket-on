package com.ticketon.api.booking;

import com.ticketon.domain.booking.BookingConsentItem;

/** 예매할 때 받는 확인의 API 이름. */
public enum BookingConsentItemCode {

    /** 취소 · 환불 규정. */
    CANCELLATION_POLICY,

    /** 연령 제한. */
    AGE_RESTRICTION,

    /** 시야제한석. */
    RESTRICTED_VIEW_SEAT,

    /** 휠체어석. */
    WHEELCHAIR_SEAT;

    static BookingConsentItemCode from(BookingConsentItem item) {
        return switch (item) {
            case CANCELLATION_POLICY -> CANCELLATION_POLICY;
            case AGE_RESTRICTION -> AGE_RESTRICTION;
            case RESTRICTED_VIEW_SEAT -> RESTRICTED_VIEW_SEAT;
            case WHEELCHAIR_SEAT -> WHEELCHAIR_SEAT;
        };
    }

    BookingConsentItem toItem() {
        return switch (this) {
            case CANCELLATION_POLICY -> BookingConsentItem.CANCELLATION_POLICY;
            case AGE_RESTRICTION -> BookingConsentItem.AGE_RESTRICTION;
            case RESTRICTED_VIEW_SEAT -> BookingConsentItem.RESTRICTED_VIEW_SEAT;
            case WHEELCHAIR_SEAT -> BookingConsentItem.WHEELCHAIR_SEAT;
        };
    }
}
