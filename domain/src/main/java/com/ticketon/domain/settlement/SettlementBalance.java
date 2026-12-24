package com.ticketon.domain.settlement;

import com.ticketon.domain.pricing.Money;

/**
 * 정산액 — 0원보다 적을 수 있다. 전원 환불하고 배상한 행사는 마이너스가 된다(docs/11 "정산액이 마이너스인 경우").
 *
 * @param won 양수면 주최자에게 보낼 돈, 음수면 주최자에게 받을 돈
 */
public record SettlementBalance(long won) {

    public boolean isNegative() {
        return won < 0;
    }

    /** 주최자에게 보낼 돈. 마이너스면 0원이다. */
    public Money payout() {
        return Money.of(Math.max(won, 0));
    }

    /** 주최자에게 받을 돈. 마이너스가 아니면 0원이다. */
    public Money shortfall() {
        return Money.of(Math.max(Math.negateExact(won), 0));
    }
}
