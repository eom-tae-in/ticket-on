package com.ticketon.application.booking.port.in;

import java.util.List;

/**
 * 티켓 화면에 보일 것 — 좌석이 주인공이다(docs/07 "티켓 화면").
 *
 * @param place      자리 — "1층 12열 7번". 수량형이면 티켓 번호 "0091-2"
 * @param zoneName   구역 이름
 * @param eventTitle 행사 이름
 * @param venueName  장소 이름
 * @param sessions   가리키는 회차 — 날짜 순
 */
public record TicketFaceResult(String place, String zoneName, String eventTitle, String venueName, List<TicketSessionResult> sessions) {
}
