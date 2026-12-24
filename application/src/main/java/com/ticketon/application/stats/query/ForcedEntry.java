package com.ticketon.application.stats.query;

import java.time.Instant;

/** 강제 통과 한 건. 누가 산 표인지는 담지 않는다. */
public record ForcedEntry(Instant enteredAt, long entranceId, long ticketId) {
}
