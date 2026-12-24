package com.ticketon.application.eventchange.port.in;

import com.ticketon.application.organizer.port.in.ActingStaff;
import java.util.Objects;

/** 한 회차의 조치 화면을 여는 입력. */
public record EventSessionQuery(ActingStaff actingStaff, long eventId, long sessionId) {

    public EventSessionQuery {
        Objects.requireNonNull(actingStaff, "actingStaff");
    }
}
