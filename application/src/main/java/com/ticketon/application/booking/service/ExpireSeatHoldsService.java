package com.ticketon.application.booking.service;

import com.ticketon.application.booking.port.in.ExpireSeatHoldsResult;
import com.ticketon.application.booking.port.in.ExpireSeatHoldsUseCase;
import com.ticketon.application.booking.port.out.SeatHoldRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;

/**
 * 시간이 끝난 선점 정리 — 찾아서 하나씩 정리한다({@link SeatHoldExpirer}). <b>트랜잭션은 선점마다 따로다</b> — 한 선점의 실패가 다른 관객이 놓친 자리를
 * 묶어 두지 않는다. 실패는 삼키지 않고 나머지를 처리한 뒤 모아 던진다.
 */
@Service
public class ExpireSeatHoldsService implements ExpireSeatHoldsUseCase {

    private final SeatHoldRepository seatHoldRepository;
    private final SeatHoldExpirer seatHoldExpirer;
    private final Clock clock;

    ExpireSeatHoldsService(SeatHoldRepository seatHoldRepository, SeatHoldExpirer seatHoldExpirer, Clock clock) {
        this.seatHoldRepository = seatHoldRepository;
        this.seatHoldExpirer = seatHoldExpirer;
        this.clock = clock;
    }

    @Override
    public ExpireSeatHoldsResult expire() {
        Instant now = clock.instant();
        int expired = 0;
        Map<Long, RuntimeException> failures = new LinkedHashMap<>();
        for (long holdId : seatHoldRepository.findIdsDueToExpire(now)) {
            try {
                if (seatHoldExpirer.expire(holdId, now)) {
                    expired++;
                }
            } catch (RuntimeException failure) {
                failures.put(holdId, failure);
            }
        }
        if (!failures.isEmpty()) {
            List<RuntimeException> causes = List.copyOf(failures.values());
            IllegalStateException failure = new IllegalStateException("정리하지 못한 선점이 있습니다: 선점 " + failures.keySet()
                    + " (정리한 선점 " + expired + "건)", causes.getFirst());
            causes.stream().skip(1).forEach(failure::addSuppressed);
            throw failure;
        }
        return new ExpireSeatHoldsResult(expired);
    }
}
