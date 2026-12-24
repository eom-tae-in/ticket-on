package com.ticketon.application.event.port.in;

import com.ticketon.application.organizer.port.in.ActingStaff;
import java.util.Objects;

/**
 * 행사 삭제 입력.
 *
 * @param actingStaff 행사를 지우는 운영진과 주최자
 * @param eventId     행사 id
 */
public record DeleteEventCommand(ActingStaff actingStaff, long eventId) {

    public DeleteEventCommand {
        Objects.requireNonNull(actingStaff, "actingStaff");
    }
}
