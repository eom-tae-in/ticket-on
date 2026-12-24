package com.ticketon.application.invitation.port.in;

import com.ticketon.application.organizer.port.in.ActingStaff;
import java.util.Objects;
import java.util.OptionalLong;

/**
 * 연석 추천 입력.
 *
 * @param actingStaff 보는 운영진과 주최자
 * @param eventId     행사 id
 * @param sessionId   초대할 회차
 * @param zoneId      고른 구역. 비어 있으면 모든 지정형 구역
 * @param count       붙어 앉을 사람 수 (1 이상)
 */
public record RecommendInvitationSeatsQuery(ActingStaff actingStaff, long eventId, long sessionId, OptionalLong zoneId, int count) {

    public RecommendInvitationSeatsQuery {
        Objects.requireNonNull(actingStaff, "actingStaff");
        Objects.requireNonNull(zoneId, "zoneId");
    }
}
