package com.ticketon.application.booking.port.in;

/**
 * 결과를 모르는 결제 맞추기 — 들어오는 포트. 결제 업체에 물어 승인됐으면 티켓을 발급하고, 승인되지 않았으면 결제 실패로 끝낸다. 승인은 났는데 자리를 확정할
 * 수 없으면 전액 환불한다. 몇 번을 불러도 결과는 한 번만 반영된다.
 */
public interface ReconcilePaymentsUseCase {

    /**
     * 승인을 요청하고 시간이 지났는데 결과를 모르는 결제를 모두 맞춘다.
     *
     * @throws IllegalStateException 맞추다 오류가 난 결제가 있으면 — 나머지는 처리했다
     */
    ReconcilePaymentsResult reconcileAll();

    /**
     * 결제 업체가 소식을 보낸 예매 건 하나를 맞춘다. 소식의 내용은 받지 않는다 — 누구나 보낼 수 있으므로 업체에 직접 묻는다. 없는 예매번호이거나 이미 끝난
     * 예매 건이면 아무것도 하지 않는다.
     */
    void reconcileOne(String bookingNumber);
}
