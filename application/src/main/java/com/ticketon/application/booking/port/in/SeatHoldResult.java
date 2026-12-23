package com.ticketon.application.booking.port.in;

import java.util.List;

/**
 * 선점의 지금 모습 — 화면 아래의 선택 목록과 합계, 위의 타이머.
 *
 * @param holdId 선점 id
 * @param sessionIds 고른 회차
 * @param bundleProductId 묶음권이면 그 상품. 아니면 null
 * @param inPayment 결제창을 열었는지
 * @param secondsLeft 서버 기준 남은 시간(초)
 * @param maxTickets 1회 선택 매수
 * @param tickets 담긴 티켓 — 담은 차례
 * @param totalPrice 합계(원) — 쿠폰을 넣기 전
 * @param awaitsRegularPriceConfirmation 정가로 진행할지 물어야 하는지
 */
public record SeatHoldResult(long holdId, List<Long> sessionIds, Long bundleProductId, boolean inPayment, long secondsLeft, int maxTickets,
        List<HeldTicketResult> tickets, long totalPrice, boolean awaitsRegularPriceConfirmation) {

    public SeatHoldResult {
        sessionIds = List.copyOf(sessionIds);
        tickets = List.copyOf(tickets);
    }
}
