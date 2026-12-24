package com.ticketon.application.booking.port.in;

import com.ticketon.domain.account.AccountRef;
import java.util.Objects;

/**
 * 예매 내역 조회 입력.
 *
 * @param account 로그인한 관객
 */
public record GetBookingHistoryQuery(AccountRef account) {

    public GetBookingHistoryQuery {
        Objects.requireNonNull(account, "account");
    }
}
