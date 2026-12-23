package com.ticketon.domain.booking;

import com.ticketon.domain.pricing.Discount;
import java.util.Objects;

/**
 * 선점이 잡은 조기예매 몫 하나 — 어느 조기예매에서, 잡은 순간의 어떤 할인으로. 뒤에 주최자가 할인을 바꾸거나 기간이 끝나도 이 몫은 이 할인이다
 * (docs/06 "가격은 선점 시점 기준").
 *
 * @param earlyBirdId 조기예매 id
 * @param discount    잡은 순간의 할인
 */
public record HeldEarlyBird(long earlyBirdId, Discount discount) {

    public HeldEarlyBird {
        if (earlyBirdId < 1) {
            throw new IllegalArgumentException("조기예매 id는 1 이상이어야 합니다: " + earlyBirdId);
        }
        Objects.requireNonNull(discount, "discount");
    }
}
