package com.ticketon.application.booking.port.in;

/** 끝나지 않은 환불 다시 요청 — 들어오는 포트. 결제 업체가 답하지 않았거나 거절한 환불을 끝날 때까지 다시 보낸다(docs/99 E "취소 · 환불"). */
public interface SendDueRefundsUseCase {

    /**
     * 다시 요청할 때가 된 환불을 하나씩 보낸다. 하나가 실패해도 나머지를 보낸다.
     *
     * @return 이번에 끝난 환불 수
     * @throws IllegalStateException 결제 업체가 거절한 환불이 있으면 — 나머지를 보낸 뒤 던진다. 사람이 까닭을 봐야 한다
     */
    int sendDue();
}
