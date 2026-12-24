package com.ticketon.application.invitation.port.in;

import com.ticketon.domain.invitation.InvitationKind;
import com.ticketon.domain.ticket.ShareLinkInvalidReason;
import com.ticketon.domain.ticket.TicketDisplayStatus;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** 초대권 링크를 연 결과. */
public sealed interface InvitationPageResult {

    /**
     * 열린 페이지.
     *
     * @param kind       개별이면 그 한 장만 보인다
     * @param recipient  받는 사람 / 용도
     * @param eventTitle 행사 이름
     * @param venueName  장소 이름
     * @param sessions   회차 — 날짜 순
     * @param tickets    티켓 — 순번 순. 회수 · 취소된 줄도 들어 있다
     */
    record Opened(InvitationKind kind, String recipient, String eventTitle, String venueName, List<InvitationSessionResult> sessions,
            List<TicketLine> tickets) implements InvitationPageResult {

        public Opened {
            sessions = List.copyOf(sessions);
            tickets = List.copyOf(tickets);
        }
    }

    /**
     * 열 수 없는 링크 — 까닭만 알린다.
     *
     * @param reason 까닭
     */
    record Invalid(ShareLinkInvalidReason reason) implements InvitationPageResult {
    }

    /**
     * 티켓 한 줄.
     *
     * @param place             자리 — "1층 2열 1번". 수량형이면 티켓 번호
     * @param zoneName          구역 이름
     * @param number            짧은 티켓 번호 "0091-1"
     * @param status            상태
     * @param statusLabel       화면에 보일 상태 — "회수됨", "취소됨 · 회차 취소"
     * @param enteredSessionIds 입장한 회차. 묶음권은 날마다 다르다
     * @param qrKey             QR 열쇠이자 한 장 공유 링크의 열쇠. QR을 그리지 않는 티켓이면 비어 있다
     */
    record TicketLine(String place, String zoneName, String number, TicketDisplayStatus status, String statusLabel,
            Set<Long> enteredSessionIds, Optional<String> qrKey) {

        public TicketLine {
            enteredSessionIds = Set.copyOf(enteredSessionIds);
        }
    }
}
