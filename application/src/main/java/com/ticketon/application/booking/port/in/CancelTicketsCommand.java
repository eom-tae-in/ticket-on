package com.ticketon.application.booking.port.in;

import com.ticketon.domain.account.AccountRef;
import com.ticketon.domain.event.EventPublicAddress;
import java.util.List;
import java.util.Objects;

/**
 * 예매 취소 입력.
 *
 * @param account              로그인한 관객
 * @param publicAddress        행사 공개 주소
 * @param choices              고른 것, 하나 이상
 * @param expectedReturnAmount 화면이 보인 환불 예정 금액(원, 배상 포함) — 지금 계산과 다르면 취소하지 않는다
 */
public record CancelTicketsCommand(AccountRef account, EventPublicAddress publicAddress, List<Choice> choices, long expectedReturnAmount) {

    public CancelTicketsCommand {
        Objects.requireNonNull(account, "account");
        Objects.requireNonNull(publicAddress, "publicAddress");
        choices = List.copyOf(choices);
        if (choices.isEmpty()) {
            throw new IllegalArgumentException("취소할 것을 하나 이상 골라야 합니다");
        }
    }

    /**
     * 고른 것 하나.
     *
     * @param ticketId 취소 화면이 준 티켓 id
     * @param count    취소할 매수. 지정석이면 1
     */
    public record Choice(long ticketId, int count) {

        public Choice {
            if (count < 1) {
                throw new IllegalArgumentException("취소할 매수는 1 이상이어야 합니다: " + count);
            }
        }
    }
}
