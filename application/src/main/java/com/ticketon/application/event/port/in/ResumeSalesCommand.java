package com.ticketon.application.event.port.in;

import com.ticketon.application.organizer.port.in.ActingStaff;
import java.util.Objects;

/**
 * 판매 재개 입력.
 *
 * @param actingStaff 판매를 다시 여는 운영진과 주최자
 * @param eventId     행사 id
 */
public record ResumeSalesCommand(ActingStaff actingStaff, long eventId) {

    public ResumeSalesCommand {
        Objects.requireNonNull(actingStaff, "actingStaff");
    }
}
