package com.ticketon.application.eventchange.port.in;

/**
 * 보류한 배상을 정하는 입력.
 *
 * @param cancellationId 주최자 취소 이력 id
 * @param pays           배상하면 true, 불가항력을 인정해 면제하면 false
 */
public record DecideHeldCompensationCommand(long cancellationId, boolean pays) {
}
