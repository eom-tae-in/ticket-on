package com.ticketon.application.payment.port.out;

/** 결제 업체 쪽 결제의 상태 — 우리가 가려 쓰는 만큼만 나눈다. */
public enum GatewayPaymentStatus {

    /** 아직 승인되지 않았다. 관객이 결제창에 있거나 인증만 마쳤다. */
    NOT_APPROVED_YET,

    /** 승인됐다. */
    APPROVED,

    /** 승인된 뒤 일부를 돌려줬다. */
    PARTIALLY_CANCELLED,

    /** 승인된 뒤 전부 돌려줬다. */
    CANCELLED,

    /** 승인되지 않고 끝났다 — 승인 거절이나 유효 시간 지남. */
    NOT_APPROVED
}
