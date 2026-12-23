package com.ticketon.application.pricing.port.in;

import com.ticketon.domain.event.EventStatus;
import java.util.List;
import java.util.Objects;

/**
 * 판매 시작 결과. 빠진 것이 있으면 시작하지 않고 그 목록을 돌려준다 — 오류가 아니라 주최자가 이어서 할 일이다(docs/03 "빠진 게 있으면 목록으로
 * 보여주고 해당 단계로 바로 이동시킵니다").
 *
 * @param status 지금 행사 상태 — 시작했으면 판매 대기, 오픈 시각이 비었거나 지났으면 판매 중. 빠진 것이 있으면 작성 중 그대로다
 * @param gaps   빠진 것, 위저드 단계 순서. 시작했으면 비어 있다
 */
public record StartSalesResult(EventStatus status, List<SalesStartGapResult> gaps) {

    public StartSalesResult {
        Objects.requireNonNull(status, "status");
        gaps = List.copyOf(gaps);
    }

    public boolean started() {
        return gaps.isEmpty();
    }
}
