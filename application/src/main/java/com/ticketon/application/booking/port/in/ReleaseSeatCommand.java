package com.ticketon.application.booking.port.in;

import com.ticketon.domain.account.AccountRef;
import java.util.Objects;

/**
 * 좌석 하나 놓기 입력.
 *
 * @param account 로그인한 관객
 * @param holdId 선점 id
 * @param seatId 다시 누른 좌석
 */
public record ReleaseSeatCommand(AccountRef account, long holdId, long seatId) {

    public ReleaseSeatCommand {
        Objects.requireNonNull(account, "account");
    }
}
