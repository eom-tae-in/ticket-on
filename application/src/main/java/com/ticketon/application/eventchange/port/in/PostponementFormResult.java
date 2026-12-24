package com.ticketon.application.eventchange.port.in;

import com.ticketon.domain.eventchange.SessionMove.DateAndTime;

/**
 * 연기 신청 화면.
 *
 * @param current           지금 일시
 * @param bookingTickets    그 회차에 쓸 수 있는 예매 티켓 수
 * @param invitationTickets 그 회차에 쓸 수 있는 초대권 티켓 수
 * @param alreadyPending    그 회차의 신청이 이미 승인을 기다리는지
 */
public record PostponementFormResult(DateAndTime current, int bookingTickets, int invitationTickets, boolean alreadyPending) {
}
