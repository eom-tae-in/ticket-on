package com.ticketon.domain.checkin;

import java.time.Instant;
import java.util.Objects;

/**
 * 그 티켓이 전에 들어간 기록 — 판정에 필요한 것만.
 *
 * @param entranceName 그때의 입구. 지운 입구도 이름이 남는다
 */
public record PastEntry(long sessionId, Instant enteredAt, String entranceName) {

    public PastEntry {
        Objects.requireNonNull(enteredAt, "enteredAt");
        Objects.requireNonNull(entranceName, "entranceName");
    }
}
