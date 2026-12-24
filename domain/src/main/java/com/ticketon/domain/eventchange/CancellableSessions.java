package com.ticketon.domain.eventchange;

import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.event.EventSchedule;
import com.ticketon.domain.event.EventSession;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 취소할 수 있는 회차 — 회차 취소는 그 회차가 시작하기 전까지, 행사 취소는 아직 시작하지 않은 회차 전부다(docs/04 "회차 취소", "행사 취소").
 */
public final class CancellableSessions {

    private final EventSchedule schedule;
    private final Instant now;

    public CancellableSessions(EventSchedule schedule, Instant now) {
        this.schedule = Objects.requireNonNull(schedule, "schedule");
        this.now = Objects.requireNonNull(now, "now");
    }

    /**
     * 회차 하나.
     *
     * @throws com.ticketon.domain.error.NotFoundException 일정에 없는 회차면
     * @throws RuleViolationException 이미 취소했거나 시작했으면
     */
    public Set<Long> one(long sessionId) {
        EventSession session = schedule.session(sessionId);
        if (session.isCancelled()) {
            throw new RuleViolationException(EventChangeErrorCode.SESSION_ALREADY_CANCELLED, "회차 " + sessionId);
        }
        if (!now.isBefore(schedule.timesOf(session).startsAt())) {
            throw new RuleViolationException(EventChangeErrorCode.SESSION_ALREADY_STARTED, "회차 " + sessionId);
        }
        return Set.of(sessionId);
    }

    /**
     * 시작하지 않은 회차 전부.
     *
     * @throws RuleViolationException 하나도 없으면({@link EventChangeErrorCode#NO_SESSION_TO_CANCEL})
     */
    public Set<Long> allUnstarted() {
        return required(schedule.unstartedSessions(now));
    }

    /**
     * 관리자가 강제로 취소할 회차(docs/01 "정지 4단계" 3단계). 이미 취소하거나 중단으로 환불한 회차는 뺀다.
     *
     * @param includingPast 지난 회차까지 — 공연이 열리지 않았다고 판단했을 때만 쓴다
     * @return 없으면 비어 있다
     */
    public Set<Long> forcedByAdmin(boolean includingPast) {
        return idsOf(includingPast ? schedule.sessions().stream().filter(session -> !session.isCancelled() && session.stoppedAt().isEmpty()).toList()
                : schedule.unstartedSessions(now));
    }

    /** 그 회차들을 취소하면 행사가 어떻게 되는지. */
    public CancellationOutcome outcomeOf(Set<Long> cancelling) {
        List<EventSession> kept = schedule.sessions().stream()
                .filter(session -> !session.isCancelled() && !cancelling.contains(session.id().orElseThrow())).toList();
        if (kept.isEmpty()) {
            return CancellationOutcome.EVENT_CANCELLED;
        }
        return kept.stream().anyMatch(session -> now.isBefore(schedule.timesOf(session).startsAt())) ? CancellationOutcome.SESSIONS_REMAIN
                : CancellationOutcome.EVENT_ENDS;
    }

    private Set<Long> required(List<EventSession> sessions) {
        if (sessions.isEmpty()) {
            throw new RuleViolationException(EventChangeErrorCode.NO_SESSION_TO_CANCEL, "행사 " + schedule.eventId());
        }
        return idsOf(sessions);
    }

    private static Set<Long> idsOf(List<EventSession> sessions) {
        return sessions.stream().map(session -> session.id().orElseThrow()).collect(Collectors.toUnmodifiableSet());
    }
}
