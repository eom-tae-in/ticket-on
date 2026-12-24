package com.ticketon.application.booking.port.in;

import com.ticketon.domain.booking.BookingErrorCode;
import com.ticketon.domain.error.NotFoundException;

/**
 * 결제창 실패 — 들어오는 포트. 카드 인증에 실패하는 등 승인을 요청하기 전에 끝난 결제를 정리한다. 자리는 지키고 남은 시간을 되살린다. 관객이 창을 닫은
 * 것이면 아무것도 바꾸지 않는다(docs/06 "실패·중단·이탈을 구분합니다").
 */
public interface ReportPaymentFailureUseCase {

    /** @throws NotFoundException 없거나 다른 관객의 예매 건이면({@link BookingErrorCode#BOOKING_NOT_FOUND}) */
    BookingPaymentResult report(ReportPaymentFailureCommand command);
}
