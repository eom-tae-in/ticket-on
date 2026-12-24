package com.ticketon.application.checkin.port.in;

import com.ticketon.application.organizer.port.in.ActingStaff;
import java.util.Objects;

/**
 * 검표 계정 비밀번호 재발급 입력.
 *
 * @param disconnectConfirmed 로그인된 태블릿이 끊긴다는 경고를 확인했는지 — 오늘 회차가 있을 때만 본다
 */
public record ReissueCheckinPasswordCommand(ActingStaff actingStaff, long eventId, boolean disconnectConfirmed) {

    public ReissueCheckinPasswordCommand {
        Objects.requireNonNull(actingStaff, "actingStaff");
    }
}
