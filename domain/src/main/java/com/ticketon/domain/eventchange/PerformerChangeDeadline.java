package com.ticketon.domain.eventchange;

import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.event.EventSchedule;
import com.ticketon.domain.event.EventSession;
import com.ticketon.domain.event.SessionMode;
import com.ticketon.domain.event.SessionTimes;
import java.time.Instant;

/**
 * 출연자 변경을 알릴 수 있는 마지막 때 — 회차형은 그 회차 시작, 종일형은 그날 운영 종료다(docs/04 "수정이 아닌 조치"). 그 뒤에 알리면 관객이 권리를 쓸
 * 때가 없다.
 *
 * @param closesAt 이때부터 알릴 수 없다
 */
public record PerformerChangeDeadline(Instant closesAt) {

    /** @throws RuleViolationException 취소했거나 멈춘 회차면 */
    public static PerformerChangeDeadline of(EventSchedule schedule, long sessionId) {
        EventSession session = schedule.session(sessionId);
        if (session.isCancelled()) {
            throw new RuleViolationException(EventChangeErrorCode.SESSION_ALREADY_CANCELLED, "회차 " + sessionId);
        }
        SessionTimes times = schedule.timesOf(session);
        return new PerformerChangeDeadline(times.mode() == SessionMode.TIMED ? times.startsAt() : times.endsAt().orElseThrow());
    }

    /** @throws RuleViolationException 때가 지났으면({@link EventChangeErrorCode#PERFORMER_CHANGE_CLOSED}) */
    public void requireOpen(Instant now) {
        if (!now.isBefore(closesAt)) {
            throw new RuleViolationException(EventChangeErrorCode.PERFORMER_CHANGE_CLOSED, "마감 " + closesAt);
        }
    }
}
