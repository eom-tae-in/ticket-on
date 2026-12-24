package com.ticketon.domain.settlement;

import com.ticketon.domain.pricing.Money;
import java.util.Objects;

/**
 * 한 행사의 정산 금액 — <b>정산 예정액 = 순매출 − 배상액 − 지연 환급액 − 수수료 − 이전 미수금</b>(docs/11 "정산 내역").
 * <pre>
 * 판매 27,800,000 − 환불 1,240,000 = 순매출 26,560,000
 * 배상 −36,000 · 지연 환급 0 · 수수료 0 · 이전 미수금 0   → 26,524,000원
 * </pre>
 * 배상과 지연 환급은 관객에게 먼저 돌려주고 주최자 몫에서 뺀다.
 *
 * @param sales              총 판매액. 변경은 환불과 새 결제로 남으므로 양쪽에 모두 든다(docs/08 "예매 변경")
 * @param refunds            환불액. 취소 수수료를 뺀, 실제로 돌려준 돈
 * @param compensation       배상액
 * @param delayRefund        공연 지연 환급액
 * @param fee                수수료. 지금은 늘 0원이다
 * @param previousReceivable 앞선 정산에서 남은 미수금
 */
public record SettlementAmounts(Money sales, Money refunds, Money compensation, Money delayRefund, Money fee, Money previousReceivable) {

    /** 예매 수수료를 받지 않고, 테스트 결제라 결제 업체 수수료도 없다(docs/11 "수수료는 0원"). 자리만 둔다. */
    public static final Money FEE = Money.ZERO;

    public SettlementAmounts {
        Objects.requireNonNull(sales, "sales");
        Objects.requireNonNull(refunds, "refunds");
        Objects.requireNonNull(compensation, "compensation");
        Objects.requireNonNull(delayRefund, "delayRefund");
        Objects.requireNonNull(fee, "fee");
        Objects.requireNonNull(previousReceivable, "previousReceivable");
        if (refunds.isGreaterThan(sales)) {
            throw new IllegalArgumentException("환불이 판매를 넘습니다: 판매 " + sales.won() + "원, 환불 " + refunds.won() + "원");
        }
    }

    /** 수수료 자리에 {@link #FEE}를 넣어 만든다. */
    public static SettlementAmounts of(Money sales, Money refunds, Money compensation, Money delayRefund, Money previousReceivable) {
        return new SettlementAmounts(sales, refunds, compensation, delayRefund, FEE, previousReceivable);
    }

    /** 순매출 = 판매 − 환불. */
    public Money netSales() {
        return sales.minus(refunds);
    }

    /** 정산 예정액. */
    public SettlementBalance balance() {
        return new SettlementBalance(netSales().won() - compensation.won() - delayRefund.won() - fee.won() - previousReceivable.won());
    }
}
