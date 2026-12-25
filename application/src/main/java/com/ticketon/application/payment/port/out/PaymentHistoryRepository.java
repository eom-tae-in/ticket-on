package com.ticketon.application.payment.port.out;

import com.ticketon.domain.payment.PaymentHistory;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;

/**
 * 결제 · 환불 내역 저장소 — 나가는 포트. 줄은 늘기만 한다 — 고치거나 지우는 메서드가 없다(docs/08 "돈이 움직일 때마다 영수증이 하나씩").
 * <p>
 * <b>잠금 — 예매 건 줄이다.</b> 내역에 줄을 더하는 흐름은 그 예매 건 줄을 먼저 잠근다.
 */
public interface PaymentHistoryRepository {

    /** 아직 저장하지 않은 줄(id가 없는 줄)을 순서대로 더한다. */
    void appendNew(PaymentHistory history);

    /** 결제를 마치지 않은 예매 건이면 비어 있다. */
    Optional<PaymentHistory> findByBooking(long bookingId);

    /**
     * 여러 예매 건의 내역을 한 번에 읽는다. 회차 취소의 예상 금액처럼 예매가 수백 건일 때 하나씩 읽지 않는다.
     *
     * @return 예매 건 id → 내역. 결제를 마치지 않은 예매 건은 들어 있지 않다
     */
    Map<Long, PaymentHistory> findByBookings(Collection<Long> bookingIds);
}
