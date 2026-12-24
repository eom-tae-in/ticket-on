package com.ticketon.application.booking.port.in;

/**
 * 예매 내역 조회 — 들어오는 포트. 행사로 묶고 예매 건으로 나눈다. <b>돈을 내고 산 표만 나온다</b> — 초대권과 공유받은 표는 나오지 않는다(docs/07 "공유
 * 링크"). 취소된 티켓도 까닭과 함께 남는다.
 */
public interface GetBookingHistoryUseCase {

    BookingHistoryResult get(GetBookingHistoryQuery query);
}
