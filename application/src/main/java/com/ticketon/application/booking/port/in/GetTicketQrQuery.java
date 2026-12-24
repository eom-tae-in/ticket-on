package com.ticketon.application.booking.port.in;

import com.ticketon.domain.account.AccountRef;
import java.util.Objects;

/**
 * 산 티켓의 QR을 여는 조회의 입력.
 *
 * @param account  로그인한 관객
 * @param ticketId 티켓 id
 */
public record GetTicketQrQuery(AccountRef account, long ticketId) {

    public GetTicketQrQuery {
        Objects.requireNonNull(account, "account");
    }
}
