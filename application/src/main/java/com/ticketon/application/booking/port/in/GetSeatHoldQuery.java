package com.ticketon.application.booking.port.in;

import com.ticketon.domain.account.AccountRef;
import java.util.Objects;

/**
 * 선점 조회 입력.
 *
 * @param account 로그인한 관객
 * @param holdId 선점 id
 */
public record GetSeatHoldQuery(AccountRef account, long holdId) {

    public GetSeatHoldQuery {
        Objects.requireNonNull(account, "account");
    }
}
