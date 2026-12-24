package com.ticketon.application.admin.port.in;

import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.ticket.TicketErrorCode;

/** QR 재발행 반려 — 들어오는 포트. QR은 그대로이고 사유를 관객에게 메일로 알린다. 조작 기록이 남는다. */
public interface RejectQrReissueUseCase {

    /**
     * @throws NotFoundException      없는 신청이면({@link TicketErrorCode#QR_REISSUE_REQUEST_NOT_FOUND})
     * @throws RuleViolationException 이미 처리한 신청이면({@link TicketErrorCode#QR_REISSUE_ALREADY_REVIEWED})
     */
    void reject(RejectQrReissueCommand command);
}
