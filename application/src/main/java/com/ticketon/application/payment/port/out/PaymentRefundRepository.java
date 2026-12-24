package com.ticketon.application.payment.port.out;

import com.ticketon.domain.payment.PaymentRefund;
import java.time.Instant;
import java.util.List;

/** 결제 업체에 보낼 환불 저장소 — 나가는 포트. 지우는 메서드가 없다. */
public interface PaymentRefundRepository {

    /** 새 환불을 넣는다. @return id가 붙은 환불 */
    PaymentRefund add(PaymentRefund refund);

    /** 요청한 결과를 쓴다. 그 사이 다른 요청이 끝낸 환불이면 그대로 둔다. */
    void update(PaymentRefund refund);

    /** 끝나지 않았고 다시 요청할 때가 된 환불 — 먼저 요청한 차례. 잠그지 않는다. */
    List<PaymentRefund> findDue(Instant now);
}
