package com.ticketon.application.booking.port.in;

import com.ticketon.domain.account.AccountRef;
import java.util.Objects;

/**
 * 정가로 진행 입력.
 *
 * @param account 로그인한 관객
 * @param holdId  선점 id
 */
public record ConfirmRegularPriceCommand(AccountRef account, long holdId) {

    public ConfirmRegularPriceCommand {
        Objects.requireNonNull(account, "account");
    }
}
