package com.ticketon.application.eventchange.port.in;

/**
 * 출연자 변경을 알린 결과.
 *
 * @param bookers     알린 예매자 수(사람)
 * @param tickets     그 회차의 유효한 예매 티켓 장수
 * @param invitations 알린 초대권 수(건)
 */
public record PerformerChangeAnnouncedResult(int bookers, int tickets, int invitations) {
}
