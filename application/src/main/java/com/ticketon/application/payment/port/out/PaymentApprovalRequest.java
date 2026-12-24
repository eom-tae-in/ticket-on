package com.ticketon.application.payment.port.out;

import com.ticketon.domain.pricing.Money;
import java.util.Objects;

/**
 * 승인 요청.
 *
 * @param paymentKey 결제창이 돌려준 결제 열쇠
 * @param orderId    결제창을 열 때 넘긴 주문 id
 * @param amount     승인할 금액 — 우리가 저장해 둔 금액이다. 주소로 돌아온 금액을 그대로 넘기지 않는다
 */
public record PaymentApprovalRequest(String paymentKey, String orderId, Money amount) {

    public PaymentApprovalRequest {
        Objects.requireNonNull(paymentKey, "paymentKey");
        Objects.requireNonNull(orderId, "orderId");
        Objects.requireNonNull(amount, "amount");
    }
}
