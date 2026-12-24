package com.ticketon.application.booking.port.in;

import com.ticketon.application.booking.port.in.CancellationFormResult.Choice;
import com.ticketon.domain.booking.BookingErrorCode;
import com.ticketon.domain.payment.PaymentRefund;
import java.time.Instant;
import java.util.List;

/**
 * 관리자가 예매 건을 보고 대신 취소한다 — 들어오는 포트(docs/08 "관리자 대신 취소"). 관리자인지는 부르는 쪽(#126)이 확인한다. 부르는 쪽의 트랜잭션에
 * 낀다.
 */
public interface ManageBookingByAdminUseCase {

    /** @throws com.ticketon.domain.error.NotFoundException 없거나 결제를 마치지 않았으면({@link BookingErrorCode#BOOKING_NOT_FOUND}) */
    BookingForAdminResult read(long bookingId);

    /**
     * 고를 것과 환불 — 금액은 문의한 시각의 규정대로다.
     *
     * @throws com.ticketon.domain.error.NotFoundException 없거나 결제를 마치지 않았으면({@link BookingErrorCode#BOOKING_NOT_FOUND})
     */
    List<Choice> choices(long bookingId, Instant inquiredAt);

    /**
     * 고른 티켓을 모두 취소하고 관객에게 알린다. 하나라도 취소할 수 없으면 아무것도 취소하지 않는다. <b>결제 업체에는 요청하지 않는다</b> — 커밋한 뒤 부르는
     * 쪽이 {@link Cancelled#refunds}를 보낸다.
     *
     * @param expectedReturnAmount 화면이 보인 환불 예정 금액(원, 배상 포함)
     * @throws com.ticketon.domain.error.RuleViolationException 문의한 시각이나 지금 취소할 수 없는 티켓이 있으면
     *                                                          ({@link BookingErrorCode#CANCELLATION_CLOSED},
     *                                                          {@link BookingErrorCode#CANCELLATION_AFTER_ENTRY})
     * @throws com.ticketon.domain.error.ConflictException      고른 티켓이 이미 취소됐거나({@link BookingErrorCode#CANCELLATION_CHOICE_OUTDATED})
     *                                                          환불액이 화면과 다르면({@link BookingErrorCode#CANCELLATION_REFUND_CHANGED})
     */
    Cancelled cancel(long bookingId, List<CancelTicketsCommand.Choice> choices, long expectedReturnAmount, Instant inquiredAt);

    /**
     * 대신 취소한 것.
     *
     * @param returnedAmount 돌려주는 금액(원) — 출연자가 바뀐 표면 배상을 더한 것이다
     * @param refunds        결제 업체에 요청할 환불
     */
    record Cancelled(int tickets, long returnedAmount, List<PaymentRefund> refunds) {
    }
}
