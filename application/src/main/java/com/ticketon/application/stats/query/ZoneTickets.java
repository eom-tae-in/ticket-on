package com.ticketon.application.stats.query;

/**
 * 한 회차 한 구역의 살아 있는 티켓 수. 취소했거나 그날을 포기한 티켓은 없다.
 *
 * @param booked      예매로 나간 티켓. 티켓은 결제가 끝나야 생기므로 결제 대기 건은 없다
 * @param bookedToday 그중 오늘 결제한 예매의 티켓
 * @param invited     초대권 티켓
 */
public record ZoneTickets(long sessionId, long zoneId, int booked, int bookedToday, int invited) {
}
