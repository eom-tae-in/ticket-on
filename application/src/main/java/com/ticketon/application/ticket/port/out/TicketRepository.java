package com.ticketon.application.ticket.port.out;

import com.ticketon.domain.ticket.PreviousQrKey;
import com.ticketon.domain.ticket.QrKey;
import com.ticketon.domain.ticket.Ticket;
import com.ticketon.domain.ticket.TicketParentKind;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * 티켓 저장소 — 티켓과 가리키는 회차, 바뀐 QR 열쇠 이력(docs/07, docs/14 "3층 — 티켓"). 지우는 메서드가 없다 — 티켓은 법정 5년 보존 대상이다.
 * <p>
 * 고칠 때는 {@code ForUpdate}로 잠그고 읽은 티켓을 바꿔 {@link #update}에 넘긴다. 취소와 부분 환불이 겹쳐도 한쪽이 다른 쪽을 옛 값으로 덮지 않게
 * 한다.
 */
public interface TicketRepository {

    /**
     * 새 티켓들을 저장한다.
     *
     * @param eventId 가리키는 회차 · 구역 · 좌석의 행사
     * @return id가 붙은 티켓, 넘긴 순서대로
     * @throws IllegalArgumentException 이미 저장된 티켓이 있으면
     */
    List<Ticket> addAll(long eventId, List<Ticket> tickets);

    /**
     * 바뀐 티켓을 저장한다 — 취소, 부분 환불, 공제 면제 · 배상 표시, 회차별 포기, 도면을 바꿀 때 옮긴 좌석. QR 열쇠는 {@link #replaceQrKey}로만 바꾼다.
     *
     * @throws IllegalArgumentException 저장 전 티켓이거나 표에 없으면
     */
    void update(Ticket ticket);

    /**
     * 재발행한 열쇠를 저장하고 옛 열쇠를 이력에 남긴다(docs/07 "QR 재발행 — 처리").
     *
     * @param reissued 이미 새 열쇠를 가진 티켓({@link Ticket#reissueKey})
     * @param previous 그때 돌려받은 옛 열쇠
     * @throws IllegalArgumentException 저장 전 티켓이거나, 표의 지금 열쇠가 옛 열쇠와 다르면
     */
    void replaceQrKey(Ticket reissued, PreviousQrKey previous);

    Optional<Ticket> findById(long ticketId);

    Optional<Ticket> findByIdForUpdate(long ticketId);

    /** 그 티켓의 행사 — 검표가 "이 행사의 티켓이 아닙니다"를 가린다. */
    Optional<Long> findEventIdOf(long ticketId);

    /** 지금 열쇠로 찾는다 — 취소된 티켓도 찾는다. 검표가 "취소된 티켓"이라고 알려 주어야 한다. */
    Optional<Ticket> findByCurrentQrKey(QrKey qrKey);

    /** 재발행 전 열쇠로 찾는다 — 있으면 위조가 아니라 "재발행으로 바뀐 QR"이다. */
    Optional<Ticket> findByPreviousQrKey(QrKey qrKey);

    /**
     * 그 티켓의 행사 — 예매 티켓이든 초대권 티켓이든.
     *
     * @throws IllegalArgumentException 표에 없는 티켓이면
     */
    long eventIdOf(long ticketId);

    /** 한 예매 건 · 초대권의 티켓, 순번 순서대로. 취소된 티켓도 들어 있다 — 예매 카드에 남는다. */
    List<Ticket> findByParent(TicketParentKind parentKind, long parentId);

    /** 여러 예매 건 · 초대권의 티켓 — 취소된 티켓도 들어 있다. 부모 id · 순번 순서다. */
    List<Ticket> findByParents(TicketParentKind parentKind, List<Long> parentIds);

    /** {@link #findByParent}와 같되 티켓 줄을 잠근다. */
    List<Ticket> findByParentForUpdate(TicketParentKind parentKind, long parentId);

    /**
     * 취소 · 회수되지 않은 티켓이 걸린 좌석만 골라 돌려준다 — 옮기거나 지울 수 없는 좌석(docs/04 "예매가 열린 뒤 수정 범위").
     *
     * @param seatIds 물어볼 좌석
     */
    Set<Long> findSeatIdsWithLiveTicket(Set<Long> seatIds);

    /** 취소 · 회수되지 않은 티켓이 그 회차들 중 하나라도 가리키는 예매 건 · 초대권의 id, 작은 것부터. 그날을 포기한 티켓은 빼고 본다. */
    List<Long> findParentIdsWithLiveTicketIn(TicketParentKind parentKind, Collection<Long> sessionIds);

    /** 취소 · 회수되지 않은 티켓이 그 회차에 걸렸는지. 묶음권에서 그날을 포기한 티켓도 살아 있는 티켓이라 센다. */
    boolean existsLiveTicketInSession(long sessionId);

    /** 취소 · 회수되지 않은 티켓이 그 구역에 걸렸는지. */
    boolean existsLiveTicketInZone(long zoneId);

    /** 그 행사에 티켓이 한 번이라도 있었는지 — 취소 · 회수된 티켓도 센다. 있었으면 행사를 지울 수 없다(docs/04). */
    boolean existsAnyTicketInEvent(long eventId);
}
