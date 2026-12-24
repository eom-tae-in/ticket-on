package com.ticketon.application.eventchange.port.in;

import com.ticketon.application.organizer.port.in.ActingStaff;
import com.ticketon.domain.event.SessionPerformers;
import java.util.Objects;
import java.util.Optional;

/**
 * 출연자 변경 알림 입력.
 *
 * @param description 바뀐 내용 — "주연 김배우 → 이배우". 관객에게 이대로 간다
 * @param performers  회차 출연 칸에 새로 적을 내용. 출연 칸이 있는 회차면 있어야 한다
 */
public record AnnouncePerformerChangeCommand(ActingStaff actingStaff, long eventId, long sessionId, String description,
        Optional<SessionPerformers> performers) {

    public AnnouncePerformerChangeCommand {
        Objects.requireNonNull(actingStaff, "actingStaff");
        Objects.requireNonNull(description, "description");
        Objects.requireNonNull(performers, "performers");
    }
}
