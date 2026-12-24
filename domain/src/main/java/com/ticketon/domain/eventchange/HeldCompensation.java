package com.ticketon.domain.eventchange;

import com.ticketon.domain.pricing.Money;
import java.util.Objects;

/** 관리자가 확인할 때까지 보류한 배상 한 줄. 배상하기로 하면 그 예매 건의 내역에 이대로 남긴다. */
public record HeldCompensation(long bookingId, TicketCompensation compensation) {

    public HeldCompensation {
        Objects.requireNonNull(compensation, "compensation");
    }

    public Money amount() {
        return compensation.amount();
    }
}
