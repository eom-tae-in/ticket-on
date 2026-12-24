package com.ticketon.application.admin.port.in;

import com.ticketon.domain.error.ConflictException;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.ticket.TicketErrorCode;

/**
 * QR 재발행 — 들어오는 포트. 고른 티켓의 열쇠를 바꿔 <b>옛 QR과 공유 링크를 바로 무효</b>로 만든다(docs/07 "QR 재발행 — 처리"). 티켓은 그대로다. 옛
 * 열쇠는 이력에 남고, 관객에게 메일과 문자가 가고, 조작 기록이 남는다.
 */
public interface ReissueTicketQrUseCase {

    /**
     * @throws NotFoundException      없는 신청이면({@link TicketErrorCode#QR_REISSUE_REQUEST_NOT_FOUND})
     * @throws RuleViolationException 이미 처리한 신청이거나({@link TicketErrorCode#QR_REISSUE_ALREADY_REVIEWED}), 고른 티켓이 그 사이
     *                                취소됐으면({@link TicketErrorCode#TICKET_ALREADY_CANCELLED})
     * @throws ConflictException      신청하지 않은 티켓이면({@link TicketErrorCode#QR_REISSUE_CHOICE_OUTDATED})
     */
    void reissue(ReissueTicketQrCommand command);
}
