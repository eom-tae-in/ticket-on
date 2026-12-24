package com.ticketon.application.booking.port.in;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * 티켓이 가리키는 회차 하나.
 *
 * @param date      날짜
 * @param startTime 시작 시각. 종일형이면 null
 * @param endTime   끝나는 시각. 종일형이거나 정하지 않았으면 null
 * @param forfeited 묶음권에서 관객이 이 날을 포기했는지
 * @param cancelled 주최자가 취소한 회차인지
 * @param entered   이 회차에 입장했는지
 */
public record TicketSessionResult(LocalDate date, LocalTime startTime, LocalTime endTime, boolean forfeited, boolean cancelled, boolean entered) {
}
