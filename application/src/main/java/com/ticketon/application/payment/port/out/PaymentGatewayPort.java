package com.ticketon.application.payment.port.out;

import com.ticketon.domain.payment.PaymentApprovalRequest;
import com.ticketon.domain.payment.PaymentCancelRequest;
import com.ticketon.domain.payment.PaymentGatewayResult;
import com.ticketon.domain.payment.PaymentLookupResult;

/**
 * 결제 업체에 승인 · 취소 · 조회를 요청한다(docs/16 "결제"). 셋 다 바깥 서버를 기다리는 일이라 <b>DB 트랜잭션 안에서 부르지 않는다</b> — 응답을
 * 기다리는 동안 좌석과 계정의 잠금을 쥐고 있게 된다.
 * <p>
 * <b>응답이 없는 것은 실패가 아니다</b>(docs/06 "응답이 안 오는 결제"). 업체가 승인하고 응답만 잃었을 수 있어, 예외로 던지지 않고 결과의 한 갈래
 * ({@link PaymentGatewayResult.NoResponse}, {@link PaymentLookupResult.Unknown})로 돌려준다.
 */
public interface PaymentGatewayPort {

    /**
     * 관객이 결제창에서 인증한 결제를 승인한다. 이때 돈이 빠져나간다. 같은 결제 열쇠로 다시 불러도 두 번 승인되지 않는다.
     */
    PaymentGatewayResult approve(PaymentApprovalRequest request);

    /** 승인된 결제의 전부 또는 일부를 돌려준다. 같은 멱등 키로 다시 불러도 한 번만 돌려준다. */
    PaymentGatewayResult cancel(PaymentCancelRequest request);

    /** 주문 id로 결제를 찾는다. 응답이 없던 승인을 맞춰 볼 때와 웹훅을 받았을 때 쓴다. */
    PaymentLookupResult findByOrderId(String orderId);
}
