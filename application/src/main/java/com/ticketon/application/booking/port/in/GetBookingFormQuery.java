package com.ticketon.application.booking.port.in;

import com.ticketon.domain.account.AccountRef;
import java.util.Objects;

/**
 * 결제 화면 조회 입력.
 *
 * @param account    로그인한 관객
 * @param holdId     선점 id
 * @param couponCode 적은 쿠폰 코드. 없으면 null
 */
public record GetBookingFormQuery(AccountRef account, long holdId, String couponCode) {

    public GetBookingFormQuery {
        Objects.requireNonNull(account, "account");
    }
}
