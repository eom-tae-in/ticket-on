package com.ticketon.application.booking.port.in;

import com.ticketon.domain.booking.BookingErrorCode;
import com.ticketon.domain.error.NotFoundException;

/** QR 재발행 신청 화면 — 들어오는 포트(docs/07 "QR 재발행 — 신청"). */
public interface GetQrReissueFormUseCase {

    /** @throws NotFoundException 없거나 다른 관객의 것이거나 결제를 마치지 않은 예매 건이면({@link BookingErrorCode#BOOKING_NOT_FOUND}) */
    QrReissueTicketsResult get(OwnBookingQuery query);
}
