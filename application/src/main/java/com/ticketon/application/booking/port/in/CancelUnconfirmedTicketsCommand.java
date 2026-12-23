package com.ticketon.application.booking.port.in;

import com.ticketon.domain.account.AccountRef;
import java.util.Objects;

/**
 * 정가로 진행하지 않기 입력.
 *
 * @param account 로그인한 관객
 * @param holdId  선점 id
 */
public record CancelUnconfirmedTicketsCommand(AccountRef account, long holdId) {

    public CancelUnconfirmedTicketsCommand {
        Objects.requireNonNull(account, "account");
    }
}
