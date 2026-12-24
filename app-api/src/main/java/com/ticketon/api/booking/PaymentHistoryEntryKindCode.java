package com.ticketon.api.booking;

import com.ticketon.domain.payment.PaymentHistoryEntryKind;

/** 결제 · 환불 내역 줄 종류의 API 이름. */
public enum PaymentHistoryEntryKindCode {

    /** 결제. */
    PAYMENT,

    /** 환불. */
    REFUND,

    /** 배상. */
    COMPENSATION,

    /** 지연 환급. */
    DELAY_REFUND;

    static PaymentHistoryEntryKindCode from(PaymentHistoryEntryKind kind) {
        return switch (kind) {
            case PAYMENT -> PAYMENT;
            case REFUND -> REFUND;
            case COMPENSATION -> COMPENSATION;
            case DELAY_REFUND -> DELAY_REFUND;
        };
    }
}
