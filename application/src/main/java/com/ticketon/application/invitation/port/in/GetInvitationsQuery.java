package com.ticketon.application.invitation.port.in;

import com.ticketon.application.organizer.port.in.ActingStaff;
import java.util.Objects;

/**
 * 초대권 목록 보기 입력.
 *
 * @param actingStaff      보는 운영진과 주최자
 * @param eventId          행사 id
 * @param recipientKeyword 받는 사람 / 용도에서 찾을 글. 비어 있으면 전부
 */
public record GetInvitationsQuery(ActingStaff actingStaff, long eventId, String recipientKeyword) {

    public GetInvitationsQuery {
        Objects.requireNonNull(actingStaff, "actingStaff");
        recipientKeyword = recipientKeyword.strip();
    }
}
