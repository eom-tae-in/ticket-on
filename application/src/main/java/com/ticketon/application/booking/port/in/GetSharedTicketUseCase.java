package com.ticketon.application.booking.port.in;

import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.ticket.TicketErrorCode;

/** 공유 링크를 연다 — 들어오는 포트. 로그인이 필요 없고, 링크를 받은 사람은 그 티켓의 QR만 본다. */
public interface GetSharedTicketUseCase {

    /**
     * @param qrKey 링크 주소의 QR 열쇠
     * @throws NotFoundException 아무 티켓도 가리키지 않으면({@link TicketErrorCode#TICKET_NOT_FOUND})
     */
    SharedTicketResult get(String qrKey);
}
