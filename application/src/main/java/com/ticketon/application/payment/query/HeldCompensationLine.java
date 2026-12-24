package com.ticketon.application.payment.query;

import java.time.Instant;

/**
 * 관리자의 확인을 기다리는 배상 한 줄.
 *
 * @param amount 배상하게 되면 받을 돈(원)
 * @param heldAt 취소된 시각
 */
public record HeldCompensationLine(long amount, Instant heldAt) {
}
