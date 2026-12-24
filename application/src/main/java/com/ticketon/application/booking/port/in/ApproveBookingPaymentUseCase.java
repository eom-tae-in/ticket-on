package com.ticketon.application.booking.port.in;

import com.ticketon.domain.booking.BookingErrorCode;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.error.RuleViolationException;

/**
 * 결제 승인 — 들어오는 포트. 관객이 결제창에서 인증하고 돌아오면 금액을 맞춰 보고 승인을 요청한다. 승인되면 자리가 팔리고 티켓이 사람 수만큼 나온다. 이미
 * 끝난 예매 건이면 다시 승인하지 않고 그 결과를 돌려준다 — 새로고침해도 두 번 결제되지 않는다.
 */
public interface ApproveBookingPaymentUseCase {

    /**
     * @throws NotFoundException      없거나 다른 관객의 예매 건이면({@link BookingErrorCode#BOOKING_NOT_FOUND})
     * @throws RuleViolationException 금액이 예매 건과 다르면({@link BookingErrorCode#PAYMENT_AMOUNT_MISMATCH})
     */
    BookingPaymentResult approve(ApproveBookingPaymentCommand command);
}
