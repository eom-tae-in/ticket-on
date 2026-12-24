package com.ticketon.domain.booking;

import com.ticketon.domain.policy.QuantityPolicy;
import com.ticketon.domain.pricing.Money;
import com.ticketon.domain.pricing.SessionPrice;
import com.ticketon.domain.ticket.Ticket;
import com.ticketon.domain.ticket.TicketSession;
import java.util.Objects;

/**
 * 묶음권에서 출연자가 바뀐 하루를 포기할 때 돌아오는 돈(docs/04 "묶음권은 바뀐 날만 포기합니다").
 * <pre>
 * 3일권 94,500원 − 쿠폰 5,000원 = 89,500원, 날마다 35,000원
 * 그날 몫 89,500 × 35,000 ÷ 105,000 = 29,833원 · 배상 10% = 2,983원
 * </pre>
 * 실제로 낸 돈을 산 때의 날짜별 가격으로 나누므로 언제 계산해도 같다. 공제는 없다.
 *
 * @param paidAmount    티켓에 실제로 낸 돈
 * @param dayPrice      산 때의 그날 가격
 * @param dayPriceTotal 산 때의 날짜별 가격 합계
 * @param refundAmount  그날 몫
 * @param compensation  배상액 — 주최자가 따로 부담한다
 */
public record BundleDayForfeit(Money paidAmount, Money dayPrice, Money dayPriceTotal, Money refundAmount, Money compensation) {

    public BundleDayForfeit {
        Objects.requireNonNull(paidAmount, "paidAmount");
        Objects.requireNonNull(dayPrice, "dayPrice");
        Objects.requireNonNull(dayPriceTotal, "dayPriceTotal");
        Objects.requireNonNull(refundAmount, "refundAmount");
        Objects.requireNonNull(compensation, "compensation");
    }

    /** @throws IllegalArgumentException 그 회차를 가리키는 예매 묶음권이 아니면 */
    public static BundleDayForfeit of(Ticket ticket, long sessionId) {
        if (!ticket.isBundle() || !ticket.parent().isBooking()) {
            throw new IllegalArgumentException("예매한 묶음권이 아닙니다: 티켓 " + ticket.number());
        }
        Money dayShare = ticket.dayShare(sessionId);
        return new BundleDayForfeit(ticket.paidAmount(),
                ticket.sessions().stream().filter(session -> session.sessionId() == sessionId).map(BundleDayForfeit::priceOf).findFirst().orElseThrow(),
                Money.sum(ticket.sessions().stream().map(BundleDayForfeit::priceOf).toList()), dayShare,
                dayShare.percentShare(QuantityPolicy.COMPENSATION_RATE));
    }

    private static Money priceOf(TicketSession session) {
        return session.purchasedPrice().map(SessionPrice::amount).orElseThrow();
    }
}
