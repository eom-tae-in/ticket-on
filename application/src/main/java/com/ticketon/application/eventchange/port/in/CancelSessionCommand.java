package com.ticketon.application.eventchange.port.in;

import com.ticketon.application.organizer.port.in.ActingStaff;
import java.util.Objects;

/**
 * 회차 취소 입력.
 *
 * @param cancellation 사유
 * @param eventTitle   확인하려고 그대로 입력한 행사명
 */
public record CancelSessionCommand(ActingStaff actingStaff, long eventId, long sessionId, ConfirmedCancellation cancellation, String eventTitle) {

    public CancelSessionCommand {
        Objects.requireNonNull(actingStaff, "actingStaff");
        Objects.requireNonNull(cancellation, "cancellation");
        Objects.requireNonNull(eventTitle, "eventTitle");
    }
}
