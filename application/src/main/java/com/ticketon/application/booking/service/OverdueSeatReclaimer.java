package com.ticketon.application.booking.service;

import com.ticketon.application.booking.port.out.SeatHoldRepository;
import com.ticketon.domain.booking.SeatHold;
import com.ticketon.domain.error.DomainException;
import com.ticketon.domain.error.ErrorCode;
import com.ticketon.domain.inventory.InventoryErrorCode;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import org.springframework.stereotype.Component;

/**
 * 자리를 못 잡았는데 그 행사에 시간이 끝난 선점이 남아 있으면 그것부터 정리하고 한 번 더 잡아 본다 — 정리 작업이 도는 사이에 이미 풀렸어야 할 자리를
 * "방금 다른 분이 선택했습니다"로 막지 않는다. 앞의 시도가 되돌려진 뒤 선점마다 따로 정리하므로 두 관객의 선점 줄을 함께 쥐지 않는다.
 */
@Component
class OverdueSeatReclaimer {

    private static final Set<ErrorCode> SEAT_SHORTAGES = Set.of(InventoryErrorCode.SEAT_ALREADY_TAKEN, InventoryErrorCode.REMAINING_NOT_ENOUGH);

    private final SeatHoldRepository seatHoldRepository;
    private final SeatHoldExpirer seatHoldExpirer;
    private final Clock clock;

    OverdueSeatReclaimer(SeatHoldRepository seatHoldRepository, SeatHoldExpirer seatHoldExpirer, Clock clock) {
        this.seatHoldRepository = seatHoldRepository;
        this.seatHoldExpirer = seatHoldExpirer;
        this.clock = clock;
    }

    /** @param attempt 자리를 잡는 트랜잭션 하나 — 트랜잭션 밖에서 부른다 */
    SeatHold hold(long eventId, Supplier<SeatHold> attempt) {
        try {
            return attempt.get();
        } catch (DomainException shortage) {
            if (!SEAT_SHORTAGES.contains(shortage.errorCode()) || !reclaim(eventId)) {
                throw shortage;
            }
            return attempt.get();
        }
    }

    private boolean reclaim(long eventId) {
        Instant now = clock.instant();
        List<Long> overdue = seatHoldRepository.findIdsDueToExpireInEvent(eventId, now);
        boolean reclaimed = false;
        for (long holdId : overdue) {
            reclaimed |= seatHoldExpirer.expire(holdId, now);
        }
        return reclaimed;
    }
}
