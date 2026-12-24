package com.ticketon.domain.booking;

/**
 * 예매 건의 결제 상태 — <b>결제가 어디까지 왔는지만</b> 나타낸다(docs/06 "예매 건의 결제 상태"). 취소는 티켓마다 기록하고, 만료는 선점의 일이라
 * 여기 없다.
 * <p>
 * 이 상수 이름은 저장소에 그대로 남으므로 바꾸지 않는다.
 */
public enum BookingPaymentStatus {

    /** 결제 대기 — 예매 건이 생겼고 관객이 결제창에 있다. 주최자 판매 현황에 넣지 않는다. */
    AWAITING_PAYMENT,

    /** 결제 완료 — 확정됐고 티켓이 있다. */
    PAID,

    /** 결제 실패 — 돈이 빠져나가지 않고 끝났다. 다시 결제하면 새 예매 건이 생긴다. */
    FAILED,

    /** 확인 필요 — 승인을 요청했는데 결과를 아직 모른다. 결제 업체에 조회해 맞춘다. */
    NEEDS_CONFIRMATION
}
