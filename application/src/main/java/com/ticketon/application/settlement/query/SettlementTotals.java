package com.ticketon.application.settlement.query;

import com.ticketon.domain.pricing.Money;
import com.ticketon.domain.settlement.SettlementAmounts;

/**
 * 한 행사의 결제 내역을 종류마다 더한 값.
 *
 * @param sales          총 판매액
 * @param refunds        환불액
 * @param compensation   배상액
 * @param delayRefund    지연 환급액
 * @param soldTickets    판 티켓 수. 뒤에 취소한 티켓도 센다 — 판매액과 같은 범위다
 * @param invitedTickets 회수하지 않은 초대권 티켓 수
 */
public record SettlementTotals(long sales, long refunds, long compensation, long delayRefund, int soldTickets, int invitedTickets) {

    /** @param previousReceivable 그 주최자의 갚지 않은 미수금 합 */
    public SettlementAmounts amounts(Money previousReceivable) {
        return SettlementAmounts.of(Money.of(sales), Money.of(refunds), Money.of(compensation), Money.of(delayRefund), previousReceivable);
    }
}
