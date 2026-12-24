package com.ticketon.application.booking.service;

import com.ticketon.application.booking.port.out.SeatHoldRepository;
import com.ticketon.domain.booking.SeatHold;
import java.time.Instant;
import java.util.Optional;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 시간이 끝난 선점 하나를 정리한다 — 선점 하나가 트랜잭션 하나다. 선점 줄을 잠그고 다시 읽어 판정하므로, 찾은 뒤 관객이 결제창을 열었거나 다른 흐름이 먼저
 * 끝냈으면 그대로 둔다. 결제창을 연 채 시간이 끝난 선점은 결제 대기 예매 건을 실패로 끝내고 함께 정리한다. 승인 결과를 모르는 예매 건이 있으면
 * 건드리지 않는다.
 */
@Component
class SeatHoldExpirer {

    private final SeatHoldRepository seatHoldRepository;
    private final HeldStock heldStock;
    private final UnsettledBookings unsettledBookings;

    SeatHoldExpirer(SeatHoldRepository seatHoldRepository, HeldStock heldStock, UnsettledBookings unsettledBookings) {
        this.seatHoldRepository = seatHoldRepository;
        this.heldStock = heldStock;
        this.unsettledBookings = unsettledBookings;
    }

    /** @return 정리했는지 */
    @Transactional
    public boolean expire(long holdId, Instant now) {
        Optional<SeatHold> found = seatHoldRepository.findByIdForUpdate(holdId);
        if (found.isEmpty()) {
            return false;
        }
        SeatHold hold = found.get();
        if (hold.isDueToExpireAt(now)) {
            heldStock.release(hold, hold.expire(now));
        } else if (hold.isPaymentOverdueAt(now) && unsettledBookings.abandon(hold, now)) {
            heldStock.release(hold, hold.expireUnpaid(now));
        } else {
            return false;
        }
        seatHoldRepository.update(hold);
        return true;
    }
}
