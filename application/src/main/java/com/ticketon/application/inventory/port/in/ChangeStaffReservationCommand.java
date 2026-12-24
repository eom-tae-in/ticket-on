package com.ticketon.application.inventory.port.in;

import com.ticketon.application.organizer.port.in.ActingStaff;
import java.util.Objects;
import java.util.Set;

/**
 * 수량형 구역의 관계자 확보 수 정하기 입력.
 *
 * @param actingStaff 바꾸는 운영진과 주최자
 * @param eventId     행사 id
 * @param zoneId      수량형 구역 id
 * @param count       관계자 확보 수 (0 이상)
 * @param sessionIds  고른 회차 id. 비어 있으면 전 회차(끝났거나 취소된 회차는 뺀다)
 */
public record ChangeStaffReservationCommand(ActingStaff actingStaff, long eventId, long zoneId, int count, Set<Long> sessionIds) {

    public ChangeStaffReservationCommand {
        Objects.requireNonNull(actingStaff, "actingStaff");
        if (count < 0) {
            throw new IllegalArgumentException("관계자 확보 수는 0 이상이어야 합니다: " + count);
        }
        sessionIds = Set.copyOf(Objects.requireNonNull(sessionIds, "sessionIds"));
    }
}
