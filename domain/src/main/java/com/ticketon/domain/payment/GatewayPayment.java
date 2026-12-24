package com.ticketon.domain.payment;

import com.ticketon.domain.pricing.Money;
import java.util.Objects;

/**
 * 결제 업체가 알려 준 결제 하나의 지금 모습.
 *
 * @param paymentKey   결제 열쇠
 * @param orderId      주문 id
 * @param status       상태
 * @param totalAmount  처음 결제한 금액
 * @param balanceAmount 취소하고 남은 금액. 취소한 적이 없으면 처음 결제한 금액과 같다
 */
public record GatewayPayment(String paymentKey, String orderId, GatewayPaymentStatus status, Money totalAmount,
        Money balanceAmount) {

    public GatewayPayment {
        Objects.requireNonNull(paymentKey, "paymentKey");
        Objects.requireNonNull(orderId, "orderId");
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(totalAmount, "totalAmount");
        Objects.requireNonNull(balanceAmount, "balanceAmount");
    }

    /** 그 금액 그대로 승인된 결제인지. */
    public boolean isApprovedFor(Money amount) {
        return status == GatewayPaymentStatus.APPROVED && totalAmount.equals(amount);
    }
}
