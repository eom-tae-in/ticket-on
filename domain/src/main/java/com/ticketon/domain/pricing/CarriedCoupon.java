package com.ticketon.domain.pricing;

import java.util.Objects;
import java.util.Optional;

/**
 * 변경하는 티켓이 새 티켓으로 가져가는 쿠폰(docs/08 "새 티켓에 쿠폰을 적용하는 법"). 새로 쓰는 것이 아니라 이미 쓴 쿠폰을 옮기는 것이라 유효 기간과
 * 횟수를 보지 않는다.
 * <table>
 *   <caption>옮기는 법</caption>
 *   <tr><th>쿠폰</th><th>새 티켓</th></tr>
 *   <tr><td>정률(20%)</td><td>새 가격에 같은 비율</td></tr>
 *   <tr><td>정액(5,000원)</td><td>기존 티켓에 나눠 둔 금액 그대로 — 새 가격을 넘지 않게</td></tr>
 * </table>
 * <b>쿠폰을 받은 티켓만 가져간다.</b> 조기예매를 고른 티켓에는 옮길 쿠폰이 없다.
 *
 * @param discount 새 티켓의 기본 가격에 적용할 할인
 */
public record CarriedCoupon(Discount discount) {

    /** 결제 업체가 받는 가장 작은 금액. 쿠폰을 옮겨도 새 티켓의 가격이 이보다 낮아지지 않는다(docs/99 E "변경"). */
    static final Money LOWEST_PAYABLE_PRICE = Money.of(100);

    public CarriedCoupon {
        Objects.requireNonNull(discount, "discount");
    }

    /**
     * 그 티켓에서 가져갈 쿠폰.
     *
     * @param replaced    바꿀 티켓의 가격
     * @param usedDiscount 그 예매 건이 쿠폰을 <b>쓴 때의</b> 할인 — 주최자가 그 뒤 쿠폰 설정을 바꿨어도 산 때의 비율이다. 쿠폰을 쓰지 않은 예매 건이면
     *                     비어 있다
     * @throws IllegalArgumentException 쿠폰을 받은 티켓인데 쓴 할인을 넘기지 않으면
     */
    public static Optional<CarriedCoupon> from(TicketPrice replaced, Optional<Discount> usedDiscount) {
        Objects.requireNonNull(usedDiscount, "usedDiscount");
        if (replaced.discountKind() != DiscountKind.COUPON) {
            return Optional.empty();
        }
        Discount used = usedDiscount.orElseThrow(() -> new IllegalArgumentException("쿠폰을 받은 티켓인데 쓴 할인이 없습니다: " + replaced));
        return Optional.of(new CarriedCoupon(switch (used) {
            case Discount.Rate rate -> rate;
            case Discount.FixedAmount _ -> Discount.fixedAmount(replaced.discountAmount());
        }));
    }

    Money applyTo(Money basePrice) {
        Money discounted = discount.applyTo(basePrice);
        Money lowest = LOWEST_PAYABLE_PRICE.min(basePrice);
        return discounted.isLessThan(lowest) ? lowest : discounted;
    }
}
