package com.ticketon.application.eventchange.port.in;

import com.ticketon.domain.eventchange.EventChangeRequestKind;
import java.time.Instant;

/** @param target 행사 이름과 바꾼 것 — 조작 기록에 남길 말 */
public record DecidedEventChangeResult(EventChangeRequestKind kind, String target, Instant decidedAt) {
}
