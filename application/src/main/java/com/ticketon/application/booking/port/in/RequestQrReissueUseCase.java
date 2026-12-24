package com.ticketon.application.booking.port.in;

import com.ticketon.domain.booking.BookingErrorCode;
import com.ticketon.domain.error.ConflictException;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.ticket.TicketErrorCode;

/**
 * QR 재발행 신청 — 들어오는 포트. <b>신청만 한다. QR은 관리자가 처리해야 바뀐다</b>(docs/07 "신청은 관객, 처리는 관리자"). 관리자는 처리 목록에서
 * 본다.
 */
public interface RequestQrReissueUseCase {

    /**
     * @throws NotFoundException 없거나 다른 관객의 것이거나 결제를 마치지 않은 예매 건이면({@link BookingErrorCode#BOOKING_NOT_FOUND})
     * @throws ConflictException 그 예매 건의 티켓이 아니거나({@link TicketErrorCode#QR_REISSUE_CHOICE_OUTDATED}), 취소됐거나
     *                           ({@link TicketErrorCode#TICKET_QR_CANCELLED}), 공연이 끝났거나({@link TicketErrorCode#TICKET_QR_ENDED}),
     *                           이미 신청했으면({@link TicketErrorCode#QR_REISSUE_ALREADY_REQUESTED})
     */
    void request(RequestQrReissueCommand command);
}
