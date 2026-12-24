package com.ticketon.application.organizer.port.in;

import java.util.Objects;

/**
 * 보낸 운영자 초대를 취소하는 입력.
 *
 * @param actingStaff  취소하는 운영진과 주최자
 * @param invitationId 취소할 초대의 id (1 이상)
 */
public record CancelStaffInvitationCommand(ActingStaff actingStaff, long invitationId) {

    public CancelStaffInvitationCommand {
        Objects.requireNonNull(actingStaff, "actingStaff");
        if (invitationId < 1) {
            throw new IllegalArgumentException("초대 id는 1 이상이어야 합니다: " + invitationId);
        }
    }
}
