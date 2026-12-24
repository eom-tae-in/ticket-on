package com.ticketon.application.booking.port.in;

import com.ticketon.domain.account.AccountRef;
import java.util.Objects;

/**
 * 예매 건 하나를 읽는 조회의 입력.
 *
 * @param account   로그인한 관객
 * @param bookingId 예매 건 id
 */
public record OwnBookingQuery(AccountRef account, long bookingId) {

    public OwnBookingQuery {
        Objects.requireNonNull(account, "account");
    }
}
