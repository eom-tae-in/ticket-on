package com.ticketon.domain.eventchange;

import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.event.EventSchedule;
import com.ticketon.domain.event.EventSession;
import com.ticketon.domain.event.SessionTimes;
import com.ticketon.domain.policy.TimePolicy;
import java.time.Instant;
import java.util.Optional;

/**
 * 공연 지연을 처리할 수 있는 회차 — 이미 시작했고, 취소 · 중단 · 지연으로 처리한 적이 없고, 행사가 끝난 지 30일이 지나지 않았다(docs/08 "공연 지연").
 *
 * @param times    예정 시각
 * @param closesAt 처리할 수 있는 마지막 때
 * @param now      지금
 */
public record DelayableSession(SessionTimes times, Instant closesAt, Instant now) {

    /** @throws RuleViolationException 처리할 수 있는 회차가 아니면 */
    public static DelayableSession of(EventSchedule schedule, long sessionId, Instant now) {
        EventSession session = schedule.session(sessionId);
        String detail = "회차 " + sessionId;
        if (session.isCancelled()) {
            throw new RuleViolationException(EventChangeErrorCode.SESSION_ALREADY_CANCELLED, detail);
        }
        if (session.stoppedAt().isPresent()) {
            throw new RuleViolationException(EventChangeErrorCode.INTERRUPTION_ALREADY_HANDLED, detail);
        }
        if (session.actualStartedAt().isPresent()) {
            throw new RuleViolationException(EventChangeErrorCode.DELAY_ALREADY_HANDLED, detail);
        }
        SessionTimes times = schedule.timesOf(session);
        if (now.isBefore(times.startsAt())) {
            throw new RuleViolationException(EventChangeErrorCode.SESSION_NOT_STARTED, detail);
        }
        Optional<Instant> eventEndsAt = schedule.eventEndsAt();
        PerformanceDelay.requireOpen(eventEndsAt.filter(endsAt -> !now.isBefore(endsAt)).orElse(null), now);
        return new DelayableSession(times, eventEndsAt.map(PerformanceDelay::closesAt).orElse(null), now);
    }

    /** 이때부터 시작했으면 처리한다 — 예정보다 30분 뒤. */
    public Instant refundableFrom() {
        return times.startsAt().plus(TimePolicy.DELAY_REFUND_MINIMUM_DELAY);
    }

    /** @throws RuleViolationException 실제 시작이 예정 시작과 지금 사이가 아니거나 30분보다 덜 늦었으면 */
    public PerformanceDelay startedAt(Instant actualStart) {
        return PerformanceDelay.judge(times, actualStart, now);
    }
}
