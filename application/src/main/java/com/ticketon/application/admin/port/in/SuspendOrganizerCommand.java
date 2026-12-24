package com.ticketon.application.admin.port.in;

import com.ticketon.domain.account.AccountRef;
import com.ticketon.domain.organizer.SuspensionStage;
import java.util.Objects;
import java.util.Set;

/**
 * 주최자 정지 입력.
 *
 * @param reason             주최자에게 알리는 사유
 * @param eventIds           2단계에서 판매를 멈추고 3단계에서 환불할 행사. 1단계와 4단계는 보지 않는다
 * @param includingPast      3 · 4단계에서 지난 회차도 환불할지 — 공연이 열리지 않은 경우
 * @param organizerName      3 · 4단계에서 확인하려고 적은 주최자명. 1 · 2단계면 null
 * @param accompliceStaffIds 4단계에서 함께 차단할 운영자. 소유자는 늘 차단한다
 */
public record SuspendOrganizerCommand(AccountRef admin, long organizerId, SuspensionStage stage, String reason, Set<Long> eventIds,
        boolean includingPast, String organizerName, Set<Long> accompliceStaffIds) {

    public SuspendOrganizerCommand {
        Objects.requireNonNull(admin, "admin");
        Objects.requireNonNull(stage, "stage");
        Objects.requireNonNull(reason, "reason");
        eventIds = Set.copyOf(eventIds);
        accompliceStaffIds = Set.copyOf(accompliceStaffIds);
    }
}
