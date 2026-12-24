package com.ticketon.application.booking.port.in;

/** 관리자 처리 화면과 알림이 티켓을 보일 말로 읽는다 — 들어오는 포트. 누가 볼 수 있는지는 부르는 쪽이 이미 확인했다. */
public interface GetQrReissueTicketsUseCase {

    /** @param bookingId 있는 예매 건 */
    QrReissueTicketsResult get(long bookingId);
}
