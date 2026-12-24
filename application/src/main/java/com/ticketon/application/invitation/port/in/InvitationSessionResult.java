package com.ticketon.application.invitation.port.in;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * 초대권이 가리키는 회차.
 *
 * @param sessionId 회차 id
 * @param date      날짜
 * @param startTime 시작 시각. 종일형이면 null
 * @param endTime   끝나는 시각. 종일형이거나 정하지 않았으면 null
 * @param cancelled 주최자가 취소한 회차인지
 */
public record InvitationSessionResult(long sessionId, LocalDate date, LocalTime startTime, LocalTime endTime, boolean cancelled) {
}
