package com.ticketon.domain.eventchange;

import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.event.SessionTimes;
import com.ticketon.domain.policy.TimePolicy;
import java.time.Duration;
import java.time.Instant;

/**
 * 공연 중단 판정(docs/08 "공연 중단") — 예정 공연 시간의 <b>절반 이하</b>만 하고 멈췄으면 그 회차를 취소한 것과 같게 처리한다. 절반을 넘게 한 뒤에는
 * 기준이 없어 처리하지 않는다. 회차형은 시작~종료, 종일형은 운영 시간으로 본다.
 * <pre>
 * 예정 2시간, 40분 만에 멈춤 → 처리    예정 2시간, 70분 만에 멈춤 → 처리하지 않음
 * </pre>
 *
 * @param startedAt 실제로 시작한 시각 — 지연을 처리한 회차면 그때 적은 시각, 아니면 예정 시각
 * @param stoppedAt 멈춘 시각
 */
public record PerformanceInterruption(Instant startedAt, Instant stoppedAt) {

    /**
     * @throws RuleViolationException 시작 전이거나, 멈춘 시각이 시작과 지금 사이가 아니거나, 예정 종료 시각이 없거나, 절반을 넘게 했으면
     */
    public static PerformanceInterruption judge(SessionTimes times, Instant startedAt, Instant stoppedAt, Instant now) {
        if (now.isBefore(times.startsAt())) {
            throw new RuleViolationException(EventChangeErrorCode.SESSION_NOT_STARTED, "시작 " + times.startsAt());
        }
        if (stoppedAt.isBefore(startedAt) || stoppedAt.isAfter(now)) {
            throw new RuleViolationException(EventChangeErrorCode.STOPPED_TIME_OUT_OF_RANGE, "시작 " + startedAt + ", 멈춤 " + stoppedAt);
        }
        Instant endsAt = times.endsAt().orElseThrow(() -> new RuleViolationException(EventChangeErrorCode.SESSION_END_TIME_REQUIRED,
                "시작 " + times.startsAt()));
        Duration planned = Duration.between(times.startsAt(), endsAt);
        Duration played = Duration.between(startedAt, stoppedAt);
        if (played.toSeconds() * 100 > planned.toSeconds() * TimePolicy.INTERRUPTION_MAXIMUM_PLAYED_SHARE.value()) {
            throw new RuleViolationException(EventChangeErrorCode.INTERRUPTION_AFTER_HALF, "예정 " + planned + ", 진행 " + played);
        }
        return new PerformanceInterruption(startedAt, stoppedAt);
    }
}
