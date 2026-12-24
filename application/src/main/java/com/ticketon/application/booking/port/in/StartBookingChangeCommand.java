package com.ticketon.application.booking.port.in;

import com.ticketon.domain.account.AccountRef;
import java.util.List;
import java.util.Objects;

/**
 * 변경할 자리 고르기 시작의 입력.
 *
 * @param account   로그인한 관객
 * @param bookingId 예매 건 id
 * @param ticketIds 바꿀 티켓 — 고른 순서대로 새 자리와 짝을 짓는다
 * @param sessionId 옮길 회차
 */
public record StartBookingChangeCommand(AccountRef account, long bookingId, List<Long> ticketIds, long sessionId) {

    public StartBookingChangeCommand {
        Objects.requireNonNull(account, "account");
        ticketIds = List.copyOf(ticketIds);
    }
}
