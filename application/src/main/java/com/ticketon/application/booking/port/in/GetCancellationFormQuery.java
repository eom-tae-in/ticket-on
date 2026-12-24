package com.ticketon.application.booking.port.in;

import com.ticketon.domain.account.AccountRef;
import com.ticketon.domain.event.EventPublicAddress;
import java.util.Objects;

/**
 * 예매 취소 화면 조회 입력.
 *
 * @param account       로그인한 관객
 * @param publicAddress 행사 공개 주소
 */
public record GetCancellationFormQuery(AccountRef account, EventPublicAddress publicAddress) {

    public GetCancellationFormQuery {
        Objects.requireNonNull(account, "account");
        Objects.requireNonNull(publicAddress, "publicAddress");
    }
}
