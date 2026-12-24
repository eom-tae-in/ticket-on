package com.ticketon.application.eventchange.port.in;

import com.ticketon.application.organizer.port.in.ActingStaff;
import com.ticketon.domain.eventchange.ChangeReason;
import com.ticketon.domain.eventchange.SessionMove.DateAndTime;
import java.util.Objects;

/** 연기 신청의 입력. */
public record RequestPostponementCommand(ActingStaff actingStaff, long eventId, long sessionId, DateAndTime newTime, ChangeReason reason) {

    public RequestPostponementCommand {
        Objects.requireNonNull(actingStaff, "actingStaff");
        Objects.requireNonNull(newTime, "newTime");
        Objects.requireNonNull(reason, "reason");
    }
}
