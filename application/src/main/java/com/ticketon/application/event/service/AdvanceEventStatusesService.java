package com.ticketon.application.event.service;

import com.ticketon.application.event.port.in.AdvanceEventStatusesResult;
import com.ticketon.application.event.port.in.AdvanceEventStatusesUseCase;
import com.ticketon.application.event.port.out.EventStatusTransitionQueryPort;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;

/**
 * 행사 상태 자동 전환 — 시간이 바꿀 수 있는 행사를 찾아 때가 된 것만 하나씩 바꾼다({@link EventStatusAdvancer}). <b>트랜잭션은 행사마다 따로다</b> —
 * 한 행사의 실패가 다른 행사의 오픈을 막지 않는다. 실패는 삼키지 않고 나머지를 처리한 뒤 모아 던진다.
 */
@Service
public class AdvanceEventStatusesService implements AdvanceEventStatusesUseCase {

    private final EventStatusTransitionQueryPort transitionQueryPort;
    private final EventStatusAdvancer advancer;
    private final Clock clock;

    public AdvanceEventStatusesService(EventStatusTransitionQueryPort transitionQueryPort, EventStatusAdvancer advancer, Clock clock) {
        this.transitionQueryPort = transitionQueryPort;
        this.advancer = advancer;
        this.clock = clock;
    }

    @Override
    public AdvanceEventStatusesResult advance() {
        Instant now = clock.instant();
        List<Long> advanced = new ArrayList<>();
        Map<Long, RuntimeException> failures = new LinkedHashMap<>();
        for (long eventId : transitionQueryPort.findEventIdsMovingWithTime()) {
            try {
                if (advancer.isDue(eventId, now) && advancer.advance(eventId, now)) {
                    advanced.add(eventId);
                }
            } catch (RuntimeException failure) {
                failures.put(eventId, failure);
            }
        }
        if (!failures.isEmpty()) {
            List<RuntimeException> causes = List.copyOf(failures.values());
            IllegalStateException failure = new IllegalStateException("상태를 바꾸지 못한 행사가 있습니다: 행사 " + failures.keySet()
                    + " (바꾼 행사 " + advanced + ")", causes.getFirst());
            causes.stream().skip(1).forEach(failure::addSuppressed);
            throw failure;
        }
        return new AdvanceEventStatusesResult(advanced);
    }
}
