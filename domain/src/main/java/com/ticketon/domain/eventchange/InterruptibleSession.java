package com.ticketon.domain.eventchange;

import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.event.EventSchedule;
import com.ticketon.domain.event.EventSession;
import com.ticketon.domain.event.SessionTimes;
import com.ticketon.domain.policy.TimePolicy;
import java.time.Duration;
import java.time.Instant;

/**
 * 공연 중단을 처리할 수 있는 회차 — 이미 시작했고, 취소하거나 중단으로 처리한 적이 없고, 예정 종료 시각이 있다(docs/08 "공연 중단").
 *
 * @param times      예정 시각
 * @param startedAt  시작한 시각 — 공연 지연을 처리한 회차면 실제 시작 시각이다. 늦게 시작한 만큼은 공연한 시간이 아니다
 * @param plannedEnd 예정 종료 시각
 * @param now        지금
 */
public record InterruptibleSession(SessionTimes times, Instant startedAt, Instant plannedEnd, Instant now) {

    /** @throws RuleViolationException 처리할 수 있는 회차가 아니면 */
    public static InterruptibleSession of(EventSchedule schedule, long sessionId, Instant now) {
        EventSession session = schedule.session(sessionId);
        String detail = "회차 " + sessionId;
        if (session.isCancelled()) {
            throw new RuleViolationException(EventChangeErrorCode.SESSION_ALREADY_CANCELLED, detail);
        }
        if (session.stoppedAt().isPresent()) {
            throw new RuleViolationException(EventChangeErrorCode.INTERRUPTION_ALREADY_HANDLED, detail);
        }
        SessionTimes times = schedule.timesOf(session);
        if (now.isBefore(times.startsAt())) {
            throw new RuleViolationException(EventChangeErrorCode.SESSION_NOT_STARTED, detail);
        }
        Instant plannedEnd = times.endsAt()
                .orElseThrow(() -> new RuleViolationException(EventChangeErrorCode.SESSION_END_TIME_REQUIRED, detail));
        return new InterruptibleSession(times, session.actualStartedAt().orElse(times.startsAt()), plannedEnd, now);
    }

    /** 이때까지 멈췄으면 처리한다 — 시작한 시각에서 예정 공연 시간의 절반이 지난 시각. */
    public Instant refundableUntil() {
        return startedAt.plusSeconds(
                Duration.between(times.startsAt(), plannedEnd).toSeconds() * TimePolicy.INTERRUPTION_MAXIMUM_PLAYED_SHARE.value() / 100);
    }

    /** @throws RuleViolationException 멈춘 시각이 시작과 지금 사이가 아니거나 절반을 넘게 공연했으면 */
    public PerformanceInterruption stopAt(Instant stoppedAt) {
        return PerformanceInterruption.judge(times, startedAt, stoppedAt, now);
    }
}
