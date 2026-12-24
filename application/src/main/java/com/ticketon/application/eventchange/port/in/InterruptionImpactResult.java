package com.ticketon.application.eventchange.port.in;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;

/**
 * 공연 중단 처리 화면(docs/08 "공연 중단").
 *
 * @param date                회차 날짜
 * @param startTime           회차 시작 시각. 종일형이면 null
 * @param startedAt           시작한 시각 — 공연 지연을 처리한 회차면 실제 시작 시각
 * @param endsAt              예정 종료 시각
 * @param refundableUntil     이때까지 멈췄으면 처리한다 — 예정 시간의 절반이 되는 시각
 * @param impact              돌려줄 것
 */
public record InterruptionImpactResult(LocalDate date, LocalTime startTime, Instant startedAt, Instant endsAt, Instant refundableUntil,
        CancellationImpact impact) {
}
