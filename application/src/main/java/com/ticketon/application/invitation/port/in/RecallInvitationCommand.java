package com.ticketon.application.invitation.port.in;

import com.ticketon.application.organizer.port.in.ActingStaff;
import java.util.Objects;
import java.util.Set;

/**
 * 초대권 회수 입력.
 *
 * @param actingStaff  회수하는 운영진과 주최자
 * @param eventId      행사 id
 * @param invitationId 초대권 id
 * @param ticketIds    회수할 티켓. 비어 있으면 남은 티켓 전부
 */
public record RecallInvitationCommand(ActingStaff actingStaff, long eventId, long invitationId, Set<Long> ticketIds) {

    public RecallInvitationCommand {
        Objects.requireNonNull(actingStaff, "actingStaff");
        ticketIds = Set.copyOf(ticketIds);
    }
}
