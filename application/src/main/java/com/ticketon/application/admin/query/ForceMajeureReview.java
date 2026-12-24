package com.ticketon.application.admin.query;

import com.ticketon.domain.eventchange.CompensationDecision;
import com.ticketon.domain.ticket.TicketCancellationReason;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * 불가항력 확인 화면(docs/04 "불가항력이면 배상이 없습니다", docs/12 "관리자 대상").
 *
 * @param cancellationId 주최자 취소 이력 id
 * @param organizerName  주최자명
 * @param eventTitle     행사 이름
 * @param reason         회차 취소 · 행사 취소 · 공연 중단
 * @param sessions       취소하거나 멈춘 회차 — 날짜 순
 * @param explanation    주최자가 적은 까닭
 * @param occurredAt     취소한 시각
 * @param bookers        배상을 보류한 예매자 수(사람)
 * @param refundAmount   그때 환불한 합계(원)
 * @param refundsOpen    그 예매자들의 환불 가운데 결제 업체가 아직 끝내지 않은 것이 있는지
 * @param heldAmount     보류한 배상 합계(원)
 * @param decision       정한 것
 * @param decidedAt      정한 시각. 기다리는 중이면 null
 */
public record ForceMajeureReview(long cancellationId, String organizerName, String eventTitle, TicketCancellationReason reason,
        List<ReviewedSession> sessions, String explanation, Instant occurredAt, int bookers, long refundAmount, boolean refundsOpen,
        long heldAmount, CompensationDecision decision, Instant decidedAt) {

    public ForceMajeureReview {
        sessions = List.copyOf(sessions);
    }

    /** @param startTime 종일형이면 null */
    public record ReviewedSession(LocalDate date, LocalTime startTime) {
    }
}
