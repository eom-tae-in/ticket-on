package com.ticketon.application.booking.port.in;

import com.ticketon.domain.account.AccountRef;
import java.util.Objects;

/**
 * 수량형 매수 정하기 입력.
 *
 * @param account 로그인한 관객
 * @param holdId 선점 id
 * @param zoneId 수량형 구역
 * @param count 매수. 묶음권이면 장수. 0이면 모두 놓는다
 */
public record ChooseTicketQuantityCommand(AccountRef account, long holdId, long zoneId, int count) {

    public ChooseTicketQuantityCommand {
        Objects.requireNonNull(account, "account");
        if (count < 0) {
            throw new IllegalArgumentException("매수는 0 이상이어야 합니다: " + count);
        }
    }
}
