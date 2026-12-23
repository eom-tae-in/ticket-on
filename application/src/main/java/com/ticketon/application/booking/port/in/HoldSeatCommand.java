package com.ticketon.application.booking.port.in;

import com.ticketon.domain.account.AccountRef;
import java.util.Objects;

/**
 * 좌석 하나 잡기 입력.
 *
 * @param account 로그인한 관객
 * @param holdId 선점 id
 * @param seatId 누른 좌석
 */
public record HoldSeatCommand(AccountRef account, long holdId, long seatId) {

    public HoldSeatCommand {
        Objects.requireNonNull(account, "account");
    }
}
