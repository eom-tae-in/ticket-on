package com.ticketon.domain.eventchange;

import com.ticketon.domain.event.EventSchedule;
import com.ticketon.domain.event.EventSession;
import com.ticketon.domain.ticket.Ticket;
import com.ticketon.domain.ticket.TicketCancellationReason;
import com.ticketon.domain.ticket.TicketSession;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * 회차 단위 취소 — 회차 취소 · 행사 취소 · 공연 중단은 처리가 같고 남는 사유만 다르다(docs/04 "회차 취소", docs/08 "주최자 귀책"). 그 회차를 가리키는
 * 유효한 티켓에 무엇을 할지 정한다.
 * <table>
 *   <caption>티켓에 하는 일</caption>
 *   <tr><th></th><th>예매 티켓</th><th>초대권 티켓</th></tr>
 *   <tr><td>회차가 하나</td><td>취소하고 남은 결제 금액 전액 환불 + 10% 배상</td><td>취소</td></tr>
 *   <tr><td>묶음권</td><td>그대로 두고 그날 몫 환불 + 그날 몫의 10% 배상</td><td>그대로 둠</td></tr>
 *   <tr><td>묶음권인데 남은 날이 없음</td><td>취소하고 남은 결제 금액 전액 환불 + 이번에 취소한 날 몫의 10% 배상</td><td>취소</td></tr>
 * </table>
 * 마지막 줄은 행사 전체가 취소된 3일권이다. 들어갈 날이 하나도 없는 티켓을 "유효"로 두지 않고, 날마다 원 미만을 버려 1~2원이 빠지는 일도 없게 한다.
 * 다른 날로 옮기지는 않는다 — 그러려면 연기를 쓴다. 입장했는지는 보지 않는다. 바뀐 것은 주최자 쪽 사정이다.
 */
public final class SessionCancellation {

    private static final Set<TicketCancellationReason> REASONS = Set.of(TicketCancellationReason.SESSION_CANCELLED,
            TicketCancellationReason.EVENT_CANCELLED, TicketCancellationReason.PERFORMANCE_STOPPED);

    private final EventSchedule schedule;
    private final Set<Long> sessionIds;
    private final TicketCancellationReason reason;
    private final CancellationCause cause;

    /**
     * @param schedule   그 행사의 일정 — 앞서 취소되거나 멈춘 회차를 안다
     * @param sessionIds 이번에 취소하거나 멈춘 회차
     * @param reason     티켓에 남는 사유 — 회차 취소 · 행사 취소 · 공연 중단
     */
    public SessionCancellation(EventSchedule schedule, Set<Long> sessionIds, TicketCancellationReason reason, CancellationCause cause) {
        this.schedule = Objects.requireNonNull(schedule, "schedule");
        this.sessionIds = Set.copyOf(sessionIds);
        this.reason = Objects.requireNonNull(reason, "reason");
        this.cause = Objects.requireNonNull(cause, "cause");
        if (sessionIds.isEmpty()) {
            throw new IllegalArgumentException("취소할 회차가 없습니다: 행사 " + schedule.eventId());
        }
        if (!REASONS.contains(reason)) {
            throw new IllegalArgumentException("주최자가 회차 단위로 취소하는 사유가 아닙니다: " + reason);
        }
    }

    /** 이번 취소가 닿는 티켓인지 — 유효하고, 대상 회차를 가리키고, 그날을 아직 포기하지 않았다. */
    public boolean affects(Ticket ticket) {
        return !ticket.isCancelled() && !affectedSessionsOf(ticket).isEmpty();
    }

    /** 티켓을 통째로 취소하는지. 아니면 그날만 빠지고 티켓은 그대로다. */
    public boolean cancelsWhole(Ticket ticket) {
        return !ticket.isBundle() || ticket.sessions().stream().noneMatch(this::remainsUsable);
    }

    /** 이 티켓에서 이번에 못 쓰게 된 회차 — 티켓이 가진 날짜 순서. */
    public List<Long> affectedSessionsOf(Ticket ticket) {
        return ticket.sessions().stream().filter(session -> !session.isForfeited()).map(TicketSession::sessionId).filter(sessionIds::contains)
                .toList();
    }

    private boolean remainsUsable(TicketSession session) {
        if (session.isForfeited() || sessionIds.contains(session.sessionId())) {
            return false;
        }
        EventSession other = schedule.session(session.sessionId());
        return !other.isCancelled() && other.stoppedAt().isEmpty();
    }

    public Set<Long> sessionIds() {
        return sessionIds;
    }

    public TicketCancellationReason reason() {
        return reason;
    }

    public CancellationCause cause() {
        return cause;
    }
}
