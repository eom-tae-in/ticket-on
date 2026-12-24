package com.ticketon.application.booking.service;

import com.ticketon.application.booking.port.out.SeatHoldRepository;
import com.ticketon.domain.account.AccountRef;
import com.ticketon.domain.booking.BookingErrorCode;
import com.ticketon.domain.booking.SeatHold;
import com.ticketon.domain.error.NotFoundException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/** 그 관객의 선점을 잠그지 않고 읽는다. 남의 선점은 없는 것으로 답한다. 다른 스냅숏 트랜잭션 안에서 부르면 그 스냅숏으로 읽는다. */
@Component
class OwnSeatHoldReader {

    private final SeatHoldRepository seatHoldRepository;

    OwnSeatHoldReader(SeatHoldRepository seatHoldRepository) {
        this.seatHoldRepository = seatHoldRepository;
    }

    /** @throws NotFoundException 없거나 다른 관객의 선점이면({@link BookingErrorCode#SEAT_HOLD_NOT_FOUND}) */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public SeatHold read(AccountRef account, long holdId) {
        return seatHoldRepository.findById(holdId)
                .filter(hold -> hold.audienceAccountId() == account.id())
                .orElseThrow(() -> new NotFoundException(BookingErrorCode.SEAT_HOLD_NOT_FOUND, "선점 " + holdId + ", 계정 " + account.id()));
    }

    /** 새 예매의 선점만 읽는다 — 변경하려고 잡은 선점은 결제 화면이 따로 있어 없는 것으로 답한다. */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public SeatHold readForNewBooking(AccountRef account, long holdId) {
        SeatHold hold = read(account, holdId);
        if (hold.replacement().isPresent()) {
            throw new NotFoundException(BookingErrorCode.SEAT_HOLD_NOT_FOUND, "변경하려고 잡은 선점 " + holdId);
        }
        return hold;
    }
}
