package com.ticketon.api.payment;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * 토스 웹훅 본문에서 쓰는 것만. 다른 종류의 웹훅이면 주문 id가 없을 수 있다.
 *
 * @param data 바뀐 결제
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record TossWebhookRequest(PaymentData data) {

    /**
     * 바뀐 결제.
     *
     * @param orderId 주문 id — 우리 예매번호
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record PaymentData(String orderId) {
    }
}
