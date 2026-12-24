package com.ticketon.application.eventchange.service;

import com.ticketon.application.booking.port.out.BookingRepository;
import com.ticketon.application.ticket.port.out.SessionChangeRepository;
import com.ticketon.application.ticket.port.out.TicketRepository;
import com.ticketon.domain.ticket.DeductionExemptionCause;
import com.ticketon.domain.ticket.SessionChange;
import com.ticketon.domain.ticket.Ticket;
import com.ticketon.domain.ticket.TicketParentKind;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import org.springframework.stereotype.Component;

/**
 * 공연은 열리지만 내용이 바뀐 회차의 표 — 출연자 변경 · 시간 변경 · 연기 · 장소 변경이 함께 쓴다. 바뀌는 때에 이미 산 유효한 예매 티켓에 공제 면제를
 * 붙이고, 알릴 사람을 모은다(docs/04 "공제 면제").
 */
@Component
class AffectedTickets {

    private final BookingRepository bookingRepository;
    private final TicketRepository ticketRepository;
    private final SessionChangeRepository sessionChangeRepository;

    AffectedTickets(BookingRepository bookingRepository, TicketRepository ticketRepository, SessionChangeRepository sessionChangeRepository) {
        this.bookingRepository = bookingRepository;
        this.ticketRepository = ticketRepository;
        this.sessionChangeRepository = sessionChangeRepository;
    }

    /**
     * 바뀐 회차의 표를 가진 사람들.
     *
     * @param bookers       예매한 관객
     * @param invitationIds 유효한 초대권 티켓이 있는 초대권
     */
    record Affected(List<Booker> bookers, List<Long> invitationIds) {

        boolean isEmpty() {
            return bookers.isEmpty() && invitationIds.isEmpty();
        }

        int ticketCount() {
            return bookers.stream().mapToInt(booker -> booker.tickets().size()).sum();
        }

        int bundleCount() {
            return (int) bookers.stream().flatMap(booker -> booker.tickets().stream()).filter(Ticket::isBundle).count();
        }
    }

    /** @param tickets 그 관객의, 바뀐 회차에 쓸 수 있는 예매 티켓 */
    record Booker(long audienceAccountId, List<Ticket> tickets) {

        boolean hasSingle() {
            return tickets.stream().anyMatch(ticket -> !ticket.isBundle());
        }

        boolean hasBundle() {
            return tickets.stream().anyMatch(Ticket::isBundle);
        }
    }

    /** 잠그지 않고 읽는다. */
    Affected read(Set<Long> sessionIds) {
        List<Long> bookingIds = ticketRepository.findParentIdsWithLiveTicketIn(TicketParentKind.BOOKING, sessionIds);
        Map<Long, List<Ticket>> byAudience = new TreeMap<>();
        ticketRepository.findByParents(TicketParentKind.BOOKING, bookingIds).stream().filter(ticket -> usableIn(ticket, sessionIds))
                .forEach(ticket -> byAudience.computeIfAbsent(audienceOf(ticket.parent().id()), _ -> new ArrayList<>()).add(ticket));
        return affected(byAudience, sessionIds);
    }

    /**
     * 공제 면제를 붙이고 저장한다. 회차 줄을 잠근 뒤에 부른다 — 그래야 그사이 확정된 결제가 빠지지 않는다. 예매 건 줄(id 순) → 티켓 줄 순서로 잠근다.
     * 묶음권에는 출연자 변경 면제가 붙지 않는다.
     */
    Affected exempt(Set<Long> sessionIds, DeductionExemptionCause cause) {
        Map<Long, List<Ticket>> byAudience = new TreeMap<>();
        for (long bookingId : ticketRepository.findParentIdsWithLiveTicketIn(TicketParentKind.BOOKING, sessionIds)) {
            long audienceAccountId = bookingRepository.findByIdForUpdate(bookingId).orElseThrow().audienceAccountId();
            for (Ticket ticket : ticketRepository.findByParentForUpdate(TicketParentKind.BOOKING, bookingId)) {
                if (!usableIn(ticket, sessionIds)) {
                    continue;
                }
                boolean exempts = cause != DeductionExemptionCause.PERFORMER_CHANGE || !ticket.isBundle();
                if (exempts && ticket.exemptFromDeduction(cause)) {
                    ticketRepository.update(ticket);
                }
                byAudience.computeIfAbsent(audienceAccountId, _ -> new ArrayList<>()).add(ticket);
            }
        }
        return affected(byAudience, sessionIds);
    }

    /** {@link #exempt}에 더해, 결제창을 연 사이에 바뀐 사람도 결제가 끝날 때 면제를 받도록 바뀐 것을 남긴다. */
    Affected exemptForChange(long eventId, Set<Long> sessionIds, DeductionExemptionCause cause, Instant changedAt) {
        sessionChangeRepository.addAll(eventId, sessionIds.stream().sorted().map(id -> new SessionChange(id, cause, changedAt)).toList());
        return exempt(sessionIds, cause);
    }

    private Affected affected(Map<Long, List<Ticket>> byAudience, Set<Long> sessionIds) {
        return new Affected(byAudience.entrySet().stream().map(booker -> new Booker(booker.getKey(), List.copyOf(booker.getValue()))).toList(),
                ticketRepository.findParentIdsWithLiveTicketIn(TicketParentKind.INVITATION, sessionIds));
    }

    private long audienceOf(long bookingId) {
        return bookingRepository.findById(bookingId).orElseThrow().audienceAccountId();
    }

    /** 그 회차들에 쓸 수 있는 초대권 티켓 수. */
    int countInvitationTickets(Set<Long> sessionIds) {
        List<Long> invitationIds = ticketRepository.findParentIdsWithLiveTicketIn(TicketParentKind.INVITATION, sessionIds);
        return (int) ticketRepository.findByParents(TicketParentKind.INVITATION, invitationIds).stream()
                .filter(ticket -> usableIn(ticket, sessionIds)).count();
    }

    static boolean usableIn(Ticket ticket, Set<Long> sessionIds) {
        return !ticket.isCancelled()
                && ticket.sessions().stream().anyMatch(session -> sessionIds.contains(session.sessionId()) && !session.isForfeited());
    }
}
