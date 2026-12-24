package com.ticketon.domain.invitation;

import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.event.EventDate;
import com.ticketon.domain.event.EventSchedule;
import com.ticketon.domain.event.EventSession;
import com.ticketon.domain.event.EventStatus;
import com.ticketon.domain.ticket.Ticket;
import java.time.Instant;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * 초대권을 발권하고 회수할 수 있는 때 — <b>판매 대기부터 그 회차가 끝날 때까지</b>(docs/09 "발권은 판매 대기부터, 회수는 회차가 끝날 때까지"). 설정
 * 수정이 아니라 운영 조치라 판매가 끝난 뒤에도 된다. 기준은 행사 전체가 아니라 고른 회차다.
 */
public final class InvitationPeriod {

    private InvitationPeriod() {
    }

    /**
     * 그 행사에서 발권할 수 있는지. 회차가 끝났는지는 {@link #requireOpenSessions}가 본다.
     *
     * @param confirmed 판매 대기에서 띄우는 확인 창에 동의했는지
     * @throws RuleViolationException 지난 행사면({@link InvitationErrorCode#SESSION_NOT_INVITABLE}), 작성 중이면({@link InvitationErrorCode#DRAFT_EVENT_NOT_INVITABLE}), 판매 대기인데 확인하지 않았으면
     *                                ({@link InvitationErrorCode#INVITATION_CONFIRMATION_REQUIRED}) — 발권할 때마다 새로 잠기는 좌석 · 회차가
     *                                생겨 그때마다 묻는다. 예매가 열린 뒤에는 원래 적용되는 규칙이라 묻지 않는다
     */
    public static void requireIssuable(EventStatus status, boolean confirmed) {
        Objects.requireNonNull(status, "status");
        if (status == EventStatus.DRAFT) {
            throw new RuleViolationException(InvitationErrorCode.DRAFT_EVENT_NOT_INVITABLE, "행사 상태 " + status);
        }
        requireNotFinished(status);
        if (status == EventStatus.AWAITING_OPEN && !confirmed) {
            throw new RuleViolationException(InvitationErrorCode.INVITATION_CONFIRMATION_REQUIRED, "행사 상태 " + status);
        }
    }

    /**
     * 고른 회차들에 초대할 수 있는지 보고 날짜 순으로 돌려준다. 여러 날을 고르면 묶음권 초대다 — 사람마다 티켓 한 장으로 날마다 들어간다.
     *
     * @throws RuleViolationException 끝났거나 취소된 회차가 있으면({@link InvitationErrorCode#SESSION_NOT_INVITABLE}), 같은 날짜의 회차가 둘이면
     *                                ({@link InvitationErrorCode#ONE_SESSION_PER_DATE})
     * @throws com.ticketon.domain.error.NotFoundException 일정에 없는 회차면
     */
    public static List<Long> requireOpenSessions(EventSchedule schedule, Set<Long> sessionIds, Instant now) {
        Objects.requireNonNull(schedule, "schedule");
        if (sessionIds.isEmpty()) {
            throw new IllegalArgumentException("회차를 하나 이상 골라야 합니다: 행사 " + schedule.eventId());
        }
        sessionIds.forEach(schedule::session);
        if (!unfinishedSessionIds(schedule, now).containsAll(sessionIds)) {
            throw new RuleViolationException(InvitationErrorCode.SESSION_NOT_INVITABLE, "행사 " + schedule.eventId() + ", 회차 " + sessionIds);
        }
        List<EventDate> dates = sessionIds.stream().map(schedule::dateOf).toList();
        if (dates.stream().map(EventDate::date).distinct().count() < dates.size()) {
            throw new RuleViolationException(InvitationErrorCode.ONE_SESSION_PER_DATE, "행사 " + schedule.eventId() + ", 회차 " + sessionIds);
        }
        return sessionIds.stream().sorted(Comparator.comparing((Long sessionId) -> schedule.dateOf(sessionId).date())).toList();
    }

    /**
     * 그 티켓을 회수할 수 있는지 — 가리키는 회차가 하나라도 남았으면 된다.
     *
     * @throws RuleViolationException 지난 행사거나 회차가 모두 끝났거나 취소됐으면({@link InvitationErrorCode#SESSION_NOT_INVITABLE})
     */
    public static void requireRecallable(EventStatus status, EventSchedule schedule, Ticket ticket, Instant now) {
        requireNotFinished(status);
        Set<Long> unfinished = unfinishedSessionIds(schedule, now);
        if (ticket.sessionIds().stream().noneMatch(unfinished::contains)) {
            throw new RuleViolationException(InvitationErrorCode.SESSION_NOT_INVITABLE,
                    "행사 " + schedule.eventId() + ", 티켓 " + ticket.id() + ", 회차 " + ticket.sessionIds());
        }
    }

    private static void requireNotFinished(EventStatus status) {
        if (status.isFinished()) {
            throw new RuleViolationException(InvitationErrorCode.SESSION_NOT_INVITABLE, "행사 상태 " + status);
        }
    }

    private static Set<Long> unfinishedSessionIds(EventSchedule schedule, Instant now) {
        Set<Long> sessionIds = new HashSet<>();
        for (EventSession session : schedule.unfinishedSessions(now)) {
            sessionIds.add(session.id().orElseThrow());
        }
        return sessionIds;
    }
}
