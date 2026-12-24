package com.ticketon.application.eventchange.port.in;

import com.ticketon.domain.eventchange.EventChangeRequestKind;
import com.ticketon.domain.eventchange.EventChangeRequestStatus;
import com.ticketon.domain.eventchange.SessionMove;
import com.ticketon.domain.eventchange.VenueMove;
import java.time.Instant;
import java.util.List;

/**
 * 관리자가 보는 신청 — 처리한 뒤에도 본다.
 *
 * @param venueMove         연기면 null
 * @param sessionMoves      옮기는 회차 — 이른 순
 * @param bookingTickets    바뀌는 회차에 지금 쓸 수 있는 예매 티켓 수
 * @param invitationTickets 바뀌는 회차에 지금 쓸 수 있는 초대권 티켓 수
 * @param newFloorPlan      좌석 배치도 함께 바꾸는지
 * @param reassignment      재배정 안. 승인했으면 재배정표
 * @param closedAt          승인 · 반려 · 취소한 시각. 기다리는 중이면 null
 * @param rejectionReason   반려 사유. 반려가 아니면 null
 */
public record EventChangeReviewResult(long requestId, EventChangeRequestKind kind, String organizerName, String eventTitle, VenueMove venueMove,
        List<SessionMove> sessionMoves, String reason, Instant requestedAt, int bookingTickets, int invitationTickets,
        boolean newFloorPlan, ReassignmentResult reassignment, EventChangeRequestStatus status, Instant closedAt, String rejectionReason) {
}
