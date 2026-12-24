package com.ticketon.application.invitation.port.in;

import com.ticketon.application.organizer.port.in.ActingStaff;
import java.util.Objects;

/**
 * 직접 알렸다고 하기 입력.
 *
 * @param actingStaff 알린 운영진과 주최자
 * @param eventId     행사 id
 * @param noticeId    직접 알려야 할 초대권 기록 id
 */
public record ConfirmDirectNoticeCommand(ActingStaff actingStaff, long eventId, long noticeId) {

    public ConfirmDirectNoticeCommand {
        Objects.requireNonNull(actingStaff, "actingStaff");
    }
}
