package com.ticketon.application.eventchange.port.in;

import com.ticketon.domain.eventchange.CancellationOutcome;

/**
 * 행사 취소의 확인 화면(docs/04 "행사 취소").
 *
 * @param eventTitle        확인하려고 입력할 행사명
 * @param cancelledSessions 취소할 회차 수 — 아직 시작하지 않은 회차
 * @param performedSessions 그대로 정산하는 회차 수
 * @param impact            돌려줄 것
 * @param outcome           취소한 뒤 행사가 어떻게 되는지
 */
public record EventCancellationImpactResult(String eventTitle, int cancelledSessions, int performedSessions, CancellationImpact impact,
        CancellationOutcome outcome) {
}
