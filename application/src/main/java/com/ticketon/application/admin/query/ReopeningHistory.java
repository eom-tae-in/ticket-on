package com.ticketon.application.admin.query;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;

/**
 * 다시 열기 신청이 이어받을 주최자의 이력(docs/01 "닫힌 주최자를 다시 열 때").
 *
 * @param organizerName              닫을 때의 주최자명 — 다시 열어도 이 이름이다
 * @param closedAt                   닫은 때. 이미 다시 열렸으면 null.
 * @param applicantWasLastOwner      신청한 사람이 닫을 때의 소유자였는지. 이미 다시 열렸으면 false.
 * @param pastEventCount             판매를 시작했던 행사 수
 * @param lastEventDate              그 행사들의 마지막 관람일. 없으면 null.
 * @param organizerCancellationCount 주최자가 회차 · 행사를 취소하거나 공연을 중단한 횟수
 * @param suspensionCount            정지를 받은 횟수
 */
public record ReopeningHistory(String organizerName, Instant closedAt, boolean applicantWasLastOwner, int pastEventCount,
        LocalDate lastEventDate, int organizerCancellationCount, int suspensionCount) {

    public ReopeningHistory {
        Objects.requireNonNull(organizerName, "organizerName");
    }
}
