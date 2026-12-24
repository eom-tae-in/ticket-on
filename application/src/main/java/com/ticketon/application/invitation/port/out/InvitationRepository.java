package com.ticketon.application.invitation.port.out;

import com.ticketon.domain.invitation.Invitation;
import com.ticketon.domain.invitation.InvitationLinkKey;
import java.util.List;
import java.util.Optional;

/**
 * 초대권 저장소 — 나가는 포트. 티켓은 {@link com.ticketon.application.ticket.port.out.TicketRepository}에 있다. 발권 · 회수는 행사 줄을 FOR UPDATE로
 * 잠근 뒤 부르므로 같은 행사의 초대권은 차례로 바뀐다. 지우는 메서드가 없다 — 회수해도 목록에 남는다.
 */
public interface InvitationRepository {

    /** @return id가 붙은 초대권, 넘긴 순서대로 */
    List<Invitation> addAll(List<Invitation> invitations);

    /** 전달 수단과 연락처를 지금 값으로 쓴다. */
    void update(Invitation invitation);

    Optional<Invitation> findById(long invitationId);

    /** 넘긴 id의 초대권. 없는 id는 빠진다. */
    List<Invitation> findByIds(List<Long> invitationIds);

    Optional<Invitation> findByLinkKey(InvitationLinkKey linkKey);

    /**
     * 한 행사의 초대권 — 최근에 발권한 것부터. 모두 회수한 초대권도 들어 있다.
     *
     * @param recipientKeyword 받는 사람 / 용도에 들어 있는 글. 대소문자를 가리지 않는다. 비어 있으면 전부
     */
    List<Invitation> findByEventId(long eventId, String recipientKeyword);
}
