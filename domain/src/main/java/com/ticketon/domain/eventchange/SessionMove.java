package com.ticketon.domain.eventchange;

import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.event.EventErrorCode;
import com.ticketon.domain.event.EventSchedule;
import com.ticketon.domain.event.EventSession;
import com.ticketon.domain.event.SessionMode;
import com.ticketon.domain.event.TimedSessionTime;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Objects;

/**
 * 회차 하나를 옮기는 일 — 새 회차를 만들지 않고 날짜를 고친다. 티켓은 회차를 가리키므로 좌석과 QR이 그대로 따라간다(docs/04 "기존 회차의 날짜를 고칩니다").
 *
 * @param before 신청할 때의 일시 — 처리한 뒤에도 무엇을 바꿨는지 본다
 * @param after  새 일시
 */
public record SessionMove(long sessionId, DateAndTime before, DateAndTime after) {

    public SessionMove {
        if (sessionId < 1) {
            throw new IllegalArgumentException("회차 id는 1 이상이어야 합니다: " + sessionId);
        }
        Objects.requireNonNull(before, "before");
        Objects.requireNonNull(after, "after");
    }

    /**
     * 날짜와 시각.
     *
     * @param startTime 회차형의 시작 시각. 종일형이면 null
     * @param endTime   회차형의 종료 시각. 비워 두었거나 종일형이면 null
     */
    public record DateAndTime(LocalDate date, LocalTime startTime, LocalTime endTime) {

        public DateAndTime {
            Objects.requireNonNull(date, "date");
            if (startTime == null && endTime != null) {
                throw new IllegalArgumentException("시작 시각 없이 종료 시각만 있습니다");
            }
        }

        public static DateAndTime of(EventSchedule schedule, long sessionId) {
            TimedSessionTime time = schedule.session(sessionId).time().orElse(null);
            return new DateAndTime(schedule.dateOf(sessionId).date(), time == null ? null : time.startTime(),
                    time == null ? null : time.end().orElse(null));
        }
    }

    /**
     * 그 회차를 옮기겠다는 계획. 기한은 없지만 아직 시작하지 않은 회차만 옮긴다 — 시작한 공연은 중단 · 지연으로 처리한다.
     *
     * @throws com.ticketon.domain.error.NotFoundException 일정에 없는 회차면
     * @throws RuleViolationException 이미 취소했거나 시작한 회차면, 새 일시가 지났거나 지금과 같으면, 회차 방식에 맞지 않는 시각이면
     */
    public static SessionMove plan(EventSchedule schedule, long sessionId, DateAndTime after, Instant now) {
        new CancellableSessions(schedule, now).one(sessionId);
        requireFitsMode(schedule, sessionId, after);
        SessionMove move = new SessionMove(sessionId, DateAndTime.of(schedule, sessionId), after);
        if (move.before.equals(after)) {
            throw new RuleViolationException(EventChangeErrorCode.SESSION_MOVE_SAME_AS_CURRENT, "회차 " + sessionId);
        }
        return move;
    }

    private static void requireFitsMode(EventSchedule schedule, long sessionId, DateAndTime after) {
        if (schedule.mode() == SessionMode.ALL_DAY && after.startTime() != null) {
            throw new RuleViolationException(EventErrorCode.ALL_DAY_SINGLE_SESSION_PER_DATE, "회차 " + sessionId);
        }
        if (schedule.mode() == SessionMode.TIMED && after.startTime() == null) {
            throw new RuleViolationException(EventErrorCode.SESSION_START_TIME_REQUIRED, "회차 " + sessionId);
        }
    }

    /**
     * 일정에 옮긴다. 그사이 바뀌었을 수 있어 옮길 수 있는지 다시 본다.
     *
     * @throws RuleViolationException 이미 취소했거나 시작한 회차면, 새 일시가 지났으면, 그 자리에 다른 회차가 있으면
     */
    void applyTo(EventSchedule schedule, Instant now) {
        new CancellableSessions(schedule, now).one(sessionId);
        if (schedule.mode() == SessionMode.ALL_DAY) {
            schedule.changeAllDaySessionDate(sessionId, after.date());
        } else {
            schedule.changeTimedSessionDateTime(sessionId, after.date(), TimedSessionTime.of(after.startTime(), after.endTime()));
        }
        EventSession moved = schedule.session(sessionId);
        if (!now.isBefore(schedule.timesOf(moved).startsAt())) {
            throw new RuleViolationException(EventChangeErrorCode.SESSION_MOVE_IN_PAST, "회차 " + sessionId);
        }
    }
}
