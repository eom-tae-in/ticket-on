package com.ticketon.application.organizer.query;

import java.time.Instant;
import java.util.Objects;

/**
 * 한 사람이 다시 열기를 신청할 수 있는 닫힌 주최자 하나(docs/01 "닫힌 주최자의 소유자였다면 '다시 열기 신청'도 보입니다").
 * 닫을 때 소유자였던 사람만 신청한다.
 *
 * @param organizerId   닫힌 주최자 id
 * @param organizerName 닫힌 주최자명
 * @param closedAt      닫은 때
 */
public record ReopenableClosedOrganizer(long organizerId, String organizerName, Instant closedAt) {

    public ReopenableClosedOrganizer {
        Objects.requireNonNull(organizerName, "organizerName");
        Objects.requireNonNull(closedAt, "closedAt");
    }
}
