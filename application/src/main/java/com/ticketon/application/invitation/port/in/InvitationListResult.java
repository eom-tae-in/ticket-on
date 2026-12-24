package com.ticketon.application.invitation.port.in;

import com.ticketon.domain.invitation.InvitationDelivery;
import com.ticketon.domain.invitation.InvitationKind;
import com.ticketon.domain.notification.ContactPoint;
import com.ticketon.domain.ticket.TicketDisplayStatus;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * 초대권 목록.
 *
 * @param invitations   초대권 — 최근에 발권한 것부터. 회수한 것도 남는다
 * @param directNotices 직접 알려야 할 초대권 — 찾는 글과 상관없이 전부
 */
public record InvitationListResult(List<InvitationLine> invitations, List<DirectNoticeLine> directNotices) {

    public InvitationListResult {
        invitations = List.copyOf(invitations);
        directNotices = List.copyOf(directNotices);
    }

    /**
     * 초대권 한 줄.
     *
     * @param invitationId 초대권 id
     * @param kind         개별 / 단체
     * @param recipient    받는 사람 / 용도
     * @param delivery     전달 수단
     * @param contact      연락처. 적지 않았으면 비어 있다
     * @param link         받는 사람의 링크
     * @param issuedAt     발권한 때
     * @param sessions     회차 — 날짜 순
     * @param tickets      티켓 — 순번 순
     */
    public record InvitationLine(long invitationId, InvitationKind kind, String recipient, InvitationDelivery delivery,
            Optional<ContactPoint> contact, String link, Instant issuedAt, List<InvitationSessionResult> sessions, List<TicketLine> tickets) {

        public InvitationLine {
            sessions = List.copyOf(sessions);
            tickets = List.copyOf(tickets);
        }
    }

    /**
     * 티켓 한 줄.
     *
     * @param ticketId    티켓 id — 일부 회수에 쓴다
     * @param label       자리 — "R석 2열 1번", "스탠딩A · 0091-1"
     * @param status      상태
     * @param statusLabel 화면에 보일 상태
     * @param cancelledAt 회수 · 취소된 때. 유효하면 비어 있다
     */
    public record TicketLine(long ticketId, String label, TicketDisplayStatus status, String statusLabel, Optional<Instant> cancelledAt) {
    }

    /**
     * 직접 알려야 할 초대권 한 줄.
     *
     * @param noticeId  기록 id
     * @param recipient 받는 사람 / 용도
     * @param summary   알릴 일 — "3월 14일(일) 19:00 회차 취소"
     * @param createdAt 생긴 때
     */
    public record DirectNoticeLine(long noticeId, String recipient, String summary, Instant createdAt) {
    }
}
