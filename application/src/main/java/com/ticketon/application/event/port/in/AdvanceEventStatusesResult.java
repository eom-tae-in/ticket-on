package com.ticketon.application.event.port.in;

import java.util.List;

/**
 * 행사 상태 자동 전환 결과.
 *
 * @param advancedEventIds 이번에 상태가 바뀐 행사 id — 행사 id 차례
 */
public record AdvanceEventStatusesResult(List<Long> advancedEventIds) {

    public AdvanceEventStatusesResult {
        advancedEventIds = List.copyOf(advancedEventIds);
    }
}
