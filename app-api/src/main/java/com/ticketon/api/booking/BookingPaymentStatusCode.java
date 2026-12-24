package com.ticketon.api.booking;

import com.ticketon.domain.booking.BookingPaymentStatus;

/** 예매 건 결제 상태의 API 이름. */
public enum BookingPaymentStatusCode {

    /** 결제 대기 — 결제창을 닫고 돌아왔다. */
    AWAITING_PAYMENT,

    /** 결제 완료. */
    PAID,

    /** 결제 실패. */
    FAILED,

    /** 확인 필요 — 결과를 기다린다. 다시 결제하면 안 된다. */
    NEEDS_CONFIRMATION;

    static BookingPaymentStatusCode from(BookingPaymentStatus status) {
        return switch (status) {
            case AWAITING_PAYMENT -> AWAITING_PAYMENT;
            case PAID -> PAID;
            case FAILED -> FAILED;
            case NEEDS_CONFIRMATION -> NEEDS_CONFIRMATION;
        };
    }
}
