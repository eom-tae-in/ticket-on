package com.ticketon.application.invitation.port.in;

import com.ticketon.application.organizer.port.in.ActingStaff;
import java.util.Objects;
import java.util.Set;

/**
 * 초대에 쓸 수 있는 자리 보기 입력.
 *
 * @param actingStaff 보는 운영진과 주최자
 * @param eventId     행사 id
 * @param sessionIds  초대할 회차
 */
public record GetInvitablePlacesQuery(ActingStaff actingStaff, long eventId, Set<Long> sessionIds) {

    public GetInvitablePlacesQuery {
        Objects.requireNonNull(actingStaff, "actingStaff");
        sessionIds = Set.copyOf(sessionIds);
    }
}
