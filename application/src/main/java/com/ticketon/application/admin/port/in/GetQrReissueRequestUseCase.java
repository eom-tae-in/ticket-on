package com.ticketon.application.admin.port.in;

import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.ticket.TicketErrorCode;

/** QR 재발행 처리 화면 — 들어오는 포트. 이미 처리한 신청도 결과와 함께 본다. */
public interface GetQrReissueRequestUseCase {

    /** @throws NotFoundException 없는 신청이면({@link TicketErrorCode#QR_REISSUE_REQUEST_NOT_FOUND}) */
    QrReissueRequestResult get(GetQrReissueRequestQuery query);
}
