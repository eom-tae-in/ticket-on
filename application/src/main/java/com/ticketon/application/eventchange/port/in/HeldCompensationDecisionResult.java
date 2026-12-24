package com.ticketon.application.eventchange.port.in;

import com.ticketon.domain.pricing.Money;
import java.time.Instant;

/**
 * 보류한 배상을 정한 결과.
 *
 * @param target    행사 이름과 취소한 것 — "여름밤 페스티벌 · 8월 29일(토) 회차 취소"
 * @param amount    보류했던 배상 합계
 * @param decidedAt 정한 시각
 */
public record HeldCompensationDecisionResult(String target, Money amount, Instant decidedAt) {
}
