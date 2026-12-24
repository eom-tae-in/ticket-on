package com.ticketon.application.payment.port.out;

import com.ticketon.domain.pricing.Money;
import java.util.Objects;

/**
 * 취소(환불) 요청. 전체 취소는 남은 금액을 그대로 넘긴다.
 *
 * @param paymentKey     결제 열쇠
 * @param amount         돌려줄 금액, 1원 이상
 * @param reason         취소 사유 — 결제 업체 기록에 남는다
 * @param idempotencyKey 멱등 키 — 같은 환불을 다시 요청해도 한 번만 돌려주게 환불마다 하나씩 정한다
 */
public record PaymentCancelRequest(String paymentKey, Money amount, String reason, String idempotencyKey) {

    public PaymentCancelRequest {
        Objects.requireNonNull(paymentKey, "paymentKey");
        Objects.requireNonNull(amount, "amount");
        Objects.requireNonNull(reason, "reason");
        Objects.requireNonNull(idempotencyKey, "idempotencyKey");
        if (amount.isZero()) {
            throw new IllegalArgumentException("돌려줄 금액은 1원 이상이어야 합니다");
        }
        if (reason.isBlank() || idempotencyKey.isBlank()) {
            throw new IllegalArgumentException("취소 사유와 멱등 키는 비울 수 없습니다");
        }
    }
}
