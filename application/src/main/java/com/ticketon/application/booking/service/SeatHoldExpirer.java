package com.ticketon.application.booking.service;

import com.ticketon.application.booking.port.out.SeatHoldRepository;
import com.ticketon.domain.booking.SeatHold;
import java.time.Instant;
import java.util.Optional;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 시간이 끝난 선점 하나를 정리한다 — 선점 하나가 트랜잭션 하나다. 선점 줄을 잠그고 다시 읽어 판정하므로, 찾은 뒤 관객이 결제창을 열었거나 다른 흐름이 먼저
 * 끝냈으면 그대로 둔다.
 */
@Component
class SeatHoldExpirer {

    private final SeatHoldRepository seatHoldRepository;
    private final HeldStock heldStock;

    SeatHoldExpirer(SeatHoldRepository seatHoldRepository, HeldStock heldStock) {
        this.seatHoldRepository = seatHoldRepository;
        this.heldStock = heldStock;
    }

    /** @return 정리했는지 */
    @Transactional
    public boolean expire(long holdId, Instant now) {
        Optional<SeatHold> found = seatHoldRepository.findByIdForUpdate(holdId);
        if (found.isEmpty() || !found.get().isDueToExpireAt(now)) {
            return false;
        }
        SeatHold hold = found.get();
        heldStock.release(hold, hold.expire(now));
        seatHoldRepository.update(hold);
        return true;
    }
}
