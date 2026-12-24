package com.ticketon.application.payment.port.out;

import java.util.Objects;

/** 주문 id로 결제를 조회한 결과 셋 — 찾음, 없음, 알 수 없음. */
public sealed interface PaymentLookupResult {

    /** 결제를 찾았다. 승인됐는지는 {@link GatewayPayment#status}로 본다. */
    record Found(GatewayPayment payment) implements PaymentLookupResult {

        public Found {
            Objects.requireNonNull(payment, "payment");
        }
    }

    /** 업체에 그 주문의 결제가 없다. 승인된 적이 없다. */
    record NotFound() implements PaymentLookupResult {
    }

    /**
     * 조회하지 못했다 — 시간 초과, 업체 서버 오류, 키 오류. 결제가 없다는 뜻이 아니므로 나중에 다시 조회한다.
     *
     * @param detail 로그에 남길 사정
     */
    record Unknown(String detail) implements PaymentLookupResult {

        public Unknown {
            Objects.requireNonNull(detail, "detail");
        }
    }
}
