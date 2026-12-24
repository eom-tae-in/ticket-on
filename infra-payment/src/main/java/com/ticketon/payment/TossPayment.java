package com.ticketon.payment;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.ticketon.application.payment.port.out.GatewayPayment;
import com.ticketon.application.payment.port.out.GatewayPaymentStatus;
import com.ticketon.domain.pricing.Money;

/** 토스페이먼츠 Payment 객체에서 쓰는 칸만 읽는다. */
@JsonIgnoreProperties(ignoreUnknown = true)
record TossPayment(String paymentKey, String orderId, String status, Long totalAmount, Long balanceAmount) {

    /**
     * @throws IllegalArgumentException 모르는 상태이거나 칸이 빠졌으면
     */
    GatewayPayment toGatewayPayment() {
        if (paymentKey == null || orderId == null || status == null || totalAmount == null || balanceAmount == null) {
            throw new IllegalArgumentException("토스 결제 응답에 필요한 칸이 없습니다: " + this);
        }
        return new GatewayPayment(paymentKey, orderId, statusOf(status), Money.of(totalAmount), Money.of(balanceAmount));
    }

    private static GatewayPaymentStatus statusOf(String status) {
        return switch (status) {
            case "READY", "IN_PROGRESS", "WAITING_FOR_DEPOSIT" -> GatewayPaymentStatus.NOT_APPROVED_YET;
            case "DONE" -> GatewayPaymentStatus.APPROVED;
            case "PARTIAL_CANCELED" -> GatewayPaymentStatus.PARTIALLY_CANCELLED;
            case "CANCELED" -> GatewayPaymentStatus.CANCELLED;
            case "ABORTED", "EXPIRED" -> GatewayPaymentStatus.NOT_APPROVED;
            default -> throw new IllegalArgumentException("모르는 토스 결제 상태입니다: " + status);
        };
    }
}
