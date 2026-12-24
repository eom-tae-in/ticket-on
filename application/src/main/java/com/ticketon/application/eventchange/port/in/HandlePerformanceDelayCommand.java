package com.ticketon.application.eventchange.port.in;

import com.ticketon.application.organizer.port.in.ActingStaff;
import java.time.Instant;
import java.util.Objects;

/**
 * 공연 지연 처리 입력.
 *
 * @param actualStart 실제로 시작한 시각
 */
public record HandlePerformanceDelayCommand(ActingStaff actingStaff, long eventId, long sessionId, Instant actualStart) {

    public HandlePerformanceDelayCommand {
        Objects.requireNonNull(actingStaff, "actingStaff");
        Objects.requireNonNull(actualStart, "actualStart");
    }
}
