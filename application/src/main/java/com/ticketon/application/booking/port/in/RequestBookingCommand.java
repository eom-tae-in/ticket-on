package com.ticketon.application.booking.port.in;

import com.ticketon.domain.account.AccountRef;
import com.ticketon.domain.booking.BookingConsentItem;
import java.util.Objects;
import java.util.Set;

/**
 * 결제 요청 입력.
 *
 * @param account        로그인한 관객
 * @param holdId         선점 id
 * @param couponCode     적은 쿠폰 코드. 없으면 null
 * @param agreedConsents 체크한 확인
 */
public record RequestBookingCommand(AccountRef account, long holdId, String couponCode, Set<BookingConsentItem> agreedConsents) {

    public RequestBookingCommand {
        Objects.requireNonNull(account, "account");
        agreedConsents = Set.copyOf(agreedConsents);
    }
}
