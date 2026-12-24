package com.ticketon.application.booking.port.in;

import com.ticketon.domain.account.AccountRef;
import com.ticketon.domain.booking.BookingConsentItem;
import java.util.Objects;
import java.util.Set;

/**
 * 변경의 새 결제 요청 입력.
 *
 * @param account               로그인한 관객
 * @param holdId                선점 id
 * @param agreedConsents        체크한 확인
 * @param expectedRefundAmount  화면이 보인 환불 합계(원)
 * @param expectedPaymentAmount 화면이 보인 결제 합계(원)
 */
public record RequestBookingChangeCommand(AccountRef account, long holdId, Set<BookingConsentItem> agreedConsents, long expectedRefundAmount,
        long expectedPaymentAmount) {

    public RequestBookingChangeCommand {
        Objects.requireNonNull(account, "account");
        agreedConsents = Set.copyOf(agreedConsents);
    }
}
