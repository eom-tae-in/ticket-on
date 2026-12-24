package com.ticketon.application.booking.port.in;

import com.ticketon.domain.account.AccountRef;
import java.util.Objects;

/**
 * 결제 승인 입력 — 결제창이 성공으로 돌려보낸 값.
 *
 * @param account       로그인한 관객
 * @param paymentKey    결제 열쇠
 * @param bookingNumber 예매번호(주문 id)
 * @param amount        관객이 인증한 금액(원)
 */
public record ApproveBookingPaymentCommand(AccountRef account, String paymentKey, String bookingNumber, long amount) {

    public ApproveBookingPaymentCommand {
        Objects.requireNonNull(account, "account");
        Objects.requireNonNull(paymentKey, "paymentKey");
        Objects.requireNonNull(bookingNumber, "bookingNumber");
    }
}
