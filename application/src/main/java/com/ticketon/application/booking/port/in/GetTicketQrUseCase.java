package com.ticketon.application.booking.port.in;

import com.ticketon.domain.error.ConflictException;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.error.PermissionDeniedException;
import com.ticketon.domain.ticket.TicketErrorCode;

/** 산 사람이 티켓의 QR을 연다 — 들어오는 포트. 같은 예매 건에서 QR을 보일 수 있는 티켓을 함께 준다(차례로 넘기기). */
public interface GetTicketQrUseCase {

    /**
     * @throws NotFoundException         없는 티켓이면({@link TicketErrorCode#TICKET_NOT_FOUND})
     * @throws PermissionDeniedException 산 사람이 아니면({@link TicketErrorCode#TICKET_NOT_OWNED})
     * @throws ConflictException         취소됐거나 회차가 모두 끝났으면({@link TicketErrorCode#TICKET_QR_CANCELLED},
     *                                   {@link TicketErrorCode#TICKET_QR_ENDED})
     */
    TicketQrResult get(GetTicketQrQuery query);
}
