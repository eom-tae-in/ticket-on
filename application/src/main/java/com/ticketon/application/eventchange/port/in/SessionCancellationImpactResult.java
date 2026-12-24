package com.ticketon.application.eventchange.port.in;

import com.ticketon.domain.eventchange.CancellationOutcome;
import java.time.LocalDate;
import java.time.LocalTime;

/**
 * 회차 취소의 비교 화면(docs/04 "회차 취소 — 흐름").
 *
 * @param eventTitle           확인하려고 입력할 행사명
 * @param date                 회차 날짜
 * @param startTime            회차 시작 시각. 종일형이면 null
 * @param impact               돌려줄 것
 * @param remainingElsewhere   지금 살 수 있는 다른 회차에 남은 자리 합계
 * @param everyoneCanMove      이 회차의 티켓 장수만큼 다른 회차에 자리가 남았는지
 * @param outcome              취소한 뒤 행사가 어떻게 되는지
 */
public record SessionCancellationImpactResult(String eventTitle, LocalDate date, LocalTime startTime, CancellationImpact impact,
        int remainingElsewhere, boolean everyoneCanMove, CancellationOutcome outcome) {
}
