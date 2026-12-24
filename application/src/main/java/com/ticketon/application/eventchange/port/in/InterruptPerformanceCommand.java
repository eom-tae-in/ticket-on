package com.ticketon.application.eventchange.port.in;

import com.ticketon.application.organizer.port.in.ActingStaff;
import java.time.Instant;
import java.util.Objects;

/**
 * 공연 중단 처리 입력.
 *
 * @param stoppedAt    멈춘 시각
 * @param cancellation 사유
 */
public record InterruptPerformanceCommand(ActingStaff actingStaff, long eventId, long sessionId, Instant stoppedAt,
        ConfirmedCancellation cancellation) {

    public InterruptPerformanceCommand {
        Objects.requireNonNull(actingStaff, "actingStaff");
        Objects.requireNonNull(stoppedAt, "stoppedAt");
        Objects.requireNonNull(cancellation, "cancellation");
    }
}
