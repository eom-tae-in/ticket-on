package com.ticketon.application.booking.port.in;

import com.ticketon.domain.account.AccountRef;
import com.ticketon.domain.ticket.QrReissueReason;
import java.util.List;
import java.util.Objects;

/**
 * QR 재발행 신청의 입력.
 *
 * @param account   로그인한 관객
 * @param bookingId 예매 건 id
 * @param ticketIds 재발행할 티켓
 * @param reason    사유
 */
public record RequestQrReissueCommand(AccountRef account, long bookingId, List<Long> ticketIds, QrReissueReason reason) {

    public RequestQrReissueCommand {
        Objects.requireNonNull(account, "account");
        Objects.requireNonNull(reason, "reason");
        ticketIds = List.copyOf(ticketIds);
    }
}
