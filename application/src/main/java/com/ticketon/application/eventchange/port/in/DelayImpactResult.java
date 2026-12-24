package com.ticketon.application.eventchange.port.in;

import com.ticketon.application.eventchange.port.in.CancellationImpact.RefundLine;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * 공연 지연 처리 화면(docs/08 "공연 지연").
 *
 * @param date           회차 날짜
 * @param startTime      회차 시작 시각. 종일형이면 null
 * @param startsAt       예정 시작 시각
 * @param refundableFrom 이때부터 시작했으면 처리한다 — 예정보다 30분 뒤
 * @param closesAt       처리할 수 있는 마지막 때 — 행사가 끝나고 30일. 종료 시각이 없는 회차가 남아 아직 모르면 null
 * @param tickets        그 회차에 입장한 예매 티켓 장수
 * @param absentTickets  입장하지 않아 대상이 아닌 예매 티켓 장수
 * @param refundLines    구역과 금액이 같은 티켓끼리 묶은 환급
 * @param refundAmount   환급 합계(원)
 */
public record DelayImpactResult(LocalDate date, LocalTime startTime, Instant startsAt, Instant refundableFrom, Instant closesAt, int tickets,
        int absentTickets, List<RefundLine> refundLines, long refundAmount) {

    public DelayImpactResult {
        refundLines = List.copyOf(refundLines);
    }
}
