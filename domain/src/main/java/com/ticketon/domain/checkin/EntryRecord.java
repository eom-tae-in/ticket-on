package com.ticketon.domain.checkin;

import java.time.Instant;
import java.util.Objects;

/**
 * 입장 기록 — 한 티켓이 한 회차에 한 번 들어간 일(docs/14 "입장은 기록으로 쌓입니다"). 고치지 않고 쌓기만 한다. 개인 동선이라 행사가 끝나고 30일 뒤
 * 통째로 지운다.
 *
 * @param entranceId 그때 그 기기가 고른 입구
 * @param forced     중복 스캔 경고를 보고 [그래도 입장 처리]로 들여보냈는지
 */
public record EntryRecord(long eventId, long ticketId, long sessionId, long entranceId, Instant enteredAt, EntryMethod method, boolean forced) {

    public EntryRecord {
        Objects.requireNonNull(enteredAt, "enteredAt");
        Objects.requireNonNull(method, "method");
    }
}
