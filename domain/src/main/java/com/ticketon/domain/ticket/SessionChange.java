package com.ticketon.domain.ticket;

import java.time.Instant;
import java.util.Objects;

/**
 * 산 표에 공제 면제를 붙인 회차 변경 하나(docs/04 "공제 면제"). 결제창을 연 채 바뀐 사람은 바뀌기 전의 회차를 보고 샀으므로, 결제가 끝났을 때 이 기록을 보고
 * 면제를 붙인다.
 *
 * @param sessionId 바뀐 회차
 * @param cause     연기 · 장소 변경 · 회차 시간 수정
 * @param changedAt 바뀐 시각
 */
public record SessionChange(long sessionId, DeductionExemptionCause cause, Instant changedAt) {

    public SessionChange {
        if (sessionId < 1) {
            throw new IllegalArgumentException("회차 id는 1 이상이어야 합니다: " + sessionId);
        }
        Objects.requireNonNull(cause, "cause");
        Objects.requireNonNull(changedAt, "changedAt");
        if (cause == DeductionExemptionCause.PERFORMER_CHANGE) {
            throw new IllegalArgumentException("출연자 변경은 따로 남깁니다: 회차 " + sessionId);
        }
    }
}
