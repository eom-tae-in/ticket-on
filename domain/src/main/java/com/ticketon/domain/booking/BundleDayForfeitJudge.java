package com.ticketon.domain.booking;

import com.ticketon.domain.error.ErrorCode;
import com.ticketon.domain.event.EventSchedule;
import com.ticketon.domain.event.EventSession;
import com.ticketon.domain.event.PerformerChange;
import com.ticketon.domain.event.SessionMode;
import com.ticketon.domain.event.SessionTimes;
import com.ticketon.domain.ticket.Ticket;
import com.ticketon.domain.ticket.TicketErrorCode;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * 묶음권의 그 날을 관객이 포기할 수 있는지(docs/04 "묶음권은 바뀐 날만 포기합니다"). 출연자가 바뀌었다는 알림보다 먼저 산 묶음권만, 그날 입장하기 전까지 포기할
 * 수 있다. 다른 날 입장했는지는 보지 않는다 — 바뀐 것은 그날이고 주최자 쪽 사정이다.
 */
public final class BundleDayForfeitJudge {

    private final EventSchedule schedule;
    private final List<PerformerChange> performerChanges;

    /**
     * @param schedule         그 행사의 지금 일정
     * @param performerChanges 그 행사에서 알린 출연자 변경 — 알린 순서대로
     */
    public BundleDayForfeitJudge(EventSchedule schedule, List<PerformerChange> performerChanges) {
        this.schedule = Objects.requireNonNull(schedule, "schedule");
        this.performerChanges = List.copyOf(performerChanges);
    }

    /** 그 묶음권에 포기할 권리를 준 변경 — 산 뒤에 알린 것만, 알린 순서대로. 없으면 포기할 수 있는 날이 아니다. */
    public List<PerformerChange> changesOf(Ticket ticket, long sessionId, Instant purchasedAt) {
        if (!ticket.isBundle() || !ticket.parent().isBooking() || !ticket.sessionIds().contains(sessionId)) {
            return List.of();
        }
        return performerChanges.stream()
                .filter(change -> change.sessionId() == sessionId && change.announcedAfter(purchasedAt))
                .toList();
    }

    /**
     * 포기할 수 없는 까닭 — 포기할 수 있으면 비어 있다.
     *
     * @param purchasedAt      그 묶음권을 산 시각
     * @param enteredOnThatDay 그 회차에 입장 기록이 있는지
     */
    public Optional<ErrorCode> refusalOf(Ticket ticket, long sessionId, Instant purchasedAt, boolean enteredOnThatDay, Instant at) {
        if (ticket.isCancelled()) {
            return Optional.of(BookingErrorCode.TICKET_CANCELLED_ALREADY);
        }
        if (changesOf(ticket, sessionId, purchasedAt).isEmpty()) {
            return Optional.of(BookingErrorCode.FORFEIT_NOT_AVAILABLE);
        }
        if (ticket.isForfeited(sessionId)) {
            return Optional.of(TicketErrorCode.SESSION_ALREADY_FORFEITED);
        }
        EventSession session = schedule.session(sessionId);
        if (session.isCancelled()) {
            return Optional.of(BookingErrorCode.FORFEIT_NOT_AVAILABLE);
        }
        if (enteredOnThatDay) {
            return Optional.of(BookingErrorCode.FORFEIT_AFTER_ENTRY);
        }
        return at.isBefore(closesAt(schedule.timesOf(session))) ? Optional.empty() : Optional.of(BookingErrorCode.FORFEIT_CLOSED);
    }

    /** 회차형은 시작, 종일형은 운영 종료 — 그 전에 입장하면 그때 막힌다. */
    private static Instant closesAt(SessionTimes times) {
        return times.mode() == SessionMode.TIMED ? times.startsAt() : times.endsAt().orElseThrow();
    }
}
