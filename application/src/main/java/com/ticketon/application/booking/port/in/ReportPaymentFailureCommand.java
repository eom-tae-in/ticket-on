package com.ticketon.application.booking.port.in;

import com.ticketon.domain.account.AccountRef;
import java.util.Objects;

/**
 * 결제창 실패 입력 — 승인을 요청하기 전에 결제창이 실패로 돌려보낸 값.
 *
 * @param account       로그인한 관객
 * @param bookingNumber 예매번호(주문 id)
 * @param code          실패 코드
 * @param message       실패 문구
 */
public record ReportPaymentFailureCommand(AccountRef account, String bookingNumber, String code, String message) {

    public ReportPaymentFailureCommand {
        Objects.requireNonNull(account, "account");
        Objects.requireNonNull(bookingNumber, "bookingNumber");
        Objects.requireNonNull(code, "code");
        Objects.requireNonNull(message, "message");
    }
}
