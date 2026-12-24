package com.ticketon.application.checkin.port.in;

/**
 * 행사의 검표 계정.
 *
 * @param loginId      검표 아이디. 아직 만들지 않았으면 null
 * @param sessionToday 오늘 회차가 있는지 — 있으면 재발급하기 전에 경고한다
 */
public record CheckinAccountResult(String loginId, boolean sessionToday) {
}
