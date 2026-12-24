package com.ticketon.application.eventchange.port.in;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;

/**
 * 출연자 변경 알림 창.
 *
 * @param date              회차 날짜
 * @param startTime         회차 시작 시각. 종일형이면 null
 * @param performers        지금 출연 칸. 비워 두었으면 null
 * @param closesAt          이때부터 알릴 수 없다
 * @param bookers           알림을 받을 예매자 수(사람)
 * @param tickets           그 회차의 유효한 예매 티켓 장수
 * @param bundleTickets     그중 묶음권 — 취소 대신 그날만 포기할 수 있다
 * @param invitations       알림을 받을 초대권 수(건)
 */
public record PerformerChangePreviewResult(LocalDate date, LocalTime startTime, String performers, Instant closesAt, int bookers, int tickets,
        int bundleTickets, int invitations) {
}
