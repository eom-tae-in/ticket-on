package com.ticketon.application.admin.port.in;

import com.ticketon.application.booking.port.in.CancelTicketsCommand;
import com.ticketon.domain.account.AccountRef;
import com.ticketon.domain.booking.BookingErrorCode;
import java.time.Instant;
import java.util.List;

/**
 * 관리자가 예매를 찾아, 우리 쪽 오류로 못 한 취소를 대신한다 — 들어오는 포트(docs/08 "관리자 대신 취소"). 메일을 보고 문의를 등록하면 처리 목록에
 * 들어가고, 오류를 확인한 뒤 대신 취소하거나 반려한다. 관리자는 금액을 정하지 않는다.
 */
public interface CancelBookingOnBehalfUseCase {

    /** 이메일이 같은 관객의 예매나, 예매번호의 끝 네 자리 이상이 같은 예매를 찾는다. 찾지 못하면 비어 있다. */
    FoundBookingsResult search(AccountRef admin, String bookingNumberOrEmail);

    /** @throws com.ticketon.domain.error.NotFoundException 없으면({@link BookingErrorCode#BOOKING_NOT_FOUND}) */
    AdminBookingResult getBooking(AccountRef admin, long bookingId);

    /**
     * 문의를 등록한다.
     *
     * @param inquiredAt 문의 메일이 도착한 시각
     * @return 문의 id
     */
    long register(AccountRef admin, long bookingId, Instant inquiredAt, String errorDescription);

    /** @throws com.ticketon.domain.error.NotFoundException 없으면({@link BookingErrorCode#CANCELLATION_INQUIRY_NOT_FOUND}) */
    CancellationInquiryReviewResult review(AccountRef admin, long inquiryId);

    /** 문의한 시각의 규정대로 취소하고 환불한다. 회차가 시작했으면 관리자도 할 수 없다. */
    void cancel(AccountRef admin, long inquiryId, List<CancelTicketsCommand.Choice> choices, long expectedReturnAmount);

    /** 오류가 없었던 것으로 확인해 취소하지 않는다. 관객에게는 받은 메일에 답장한다. */
    void reject(AccountRef admin, long inquiryId, String reason);
}
