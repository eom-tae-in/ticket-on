package com.ticketon.application.inventory.port.in;

import com.ticketon.application.organizer.port.in.ActingStaff;
import java.util.Objects;
import java.util.Set;

/**
 * 판매 제외 좌석 정하기 · 풀기 입력.
 *
 * @param actingStaff 바꾸는 운영진과 주최자
 * @param eventId     행사 id
 * @param seatIds     고른 좌석 id
 * @param excluded    판매 제외할지(true) 풀지(false)
 * @param sessionIds  고른 회차 id. 비어 있으면 전 회차(끝났거나 취소된 회차는 뺀다)
 */
public record ChangeSeatExclusionCommand(ActingStaff actingStaff, long eventId, Set<Long> seatIds, boolean excluded, Set<Long> sessionIds) {

    public ChangeSeatExclusionCommand {
        Objects.requireNonNull(actingStaff, "actingStaff");
        seatIds = Set.copyOf(Objects.requireNonNull(seatIds, "seatIds"));
        sessionIds = Set.copyOf(Objects.requireNonNull(sessionIds, "sessionIds"));
    }
}
