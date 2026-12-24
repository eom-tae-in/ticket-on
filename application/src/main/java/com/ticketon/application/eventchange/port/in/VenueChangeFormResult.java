package com.ticketon.application.eventchange.port.in;

import com.ticketon.domain.event.Venue;
import com.ticketon.domain.eventchange.SessionMove.DateAndTime;
import java.util.List;

/**
 * 장소 변경 신청 화면.
 *
 * @param needsApproval     승인이 필요한지. 아니면 기본 정보에서 바로 고친다
 * @param sessions          옮겨 갈 회차 — 이른 순
 * @param bookingTickets    그 회차들에 쓸 수 있는 예매 티켓 수. 묶음권은 한 장으로 센다
 * @param invitationTickets 그 회차들에 쓸 수 있는 초대권 티켓 수
 * @param alreadyPending    장소 변경 신청이 이미 승인을 기다리는지
 */
public record VenueChangeFormResult(Venue current, boolean needsApproval, List<MovingSession> sessions, int bookingTickets,
        int invitationTickets, boolean alreadyPending) {

    /** @param movable 아직 시작하지 않아 일시도 함께 바꿀 수 있는지 */
    public record MovingSession(long sessionId, DateAndTime current, boolean movable) {
    }
}
