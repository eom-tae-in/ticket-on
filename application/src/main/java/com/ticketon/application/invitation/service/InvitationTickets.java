package com.ticketon.application.invitation.service;

import com.ticketon.application.checkin.port.out.EntryRecordRepository;
import com.ticketon.application.event.port.out.EventScheduleRepository;
import com.ticketon.application.invitation.port.in.InvitationSessionResult;
import com.ticketon.application.ticket.port.out.TicketDestinationQueryPort;
import com.ticketon.application.ticket.port.out.TicketRepository;
import com.ticketon.application.ticket.query.TicketDestination;
import com.ticketon.domain.event.EventSchedule;
import com.ticketon.domain.event.SeatLabel;
import com.ticketon.domain.event.SessionTimes;
import com.ticketon.domain.ticket.Ticket;
import com.ticketon.domain.ticket.TicketDisplay;
import com.ticketon.domain.ticket.TicketParentKind;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/** 초대권의 티켓을 화면에 보일 자리 · 회차와 함께 읽는다. 회수한 뒤 행사에서 지운 좌석 · 회차도 원래대로 보인다. */
@Component
class InvitationTickets {

    private final TicketRepository ticketRepository;
    private final TicketDestinationQueryPort destinationQueryPort;
    private final EventScheduleRepository scheduleRepository;
    private final EntryRecordRepository entryRecordRepository;

    InvitationTickets(TicketRepository ticketRepository, TicketDestinationQueryPort destinationQueryPort,
            EventScheduleRepository scheduleRepository, EntryRecordRepository entryRecordRepository) {
        this.ticketRepository = ticketRepository;
        this.destinationQueryPort = destinationQueryPort;
        this.scheduleRepository = scheduleRepository;
        this.entryRecordRepository = entryRecordRepository;
    }

    /** 한 행사의 초대권들의 티켓. */
    Shown read(long eventId, List<Long> invitationIds) {
        List<Ticket> tickets = ticketRepository.findByParents(TicketParentKind.INVITATION, invitationIds);
        List<Long> ticketIds = tickets.stream().map(ticket -> ticket.id().orElseThrow()).toList();
        return new Shown(tickets.stream().collect(Collectors.groupingBy(ticket -> ticket.parent().id())),
                destinationQueryPort.findByTicketIds(ticketIds),
                scheduleRepository.findByEventId(eventId).map(InvitationTickets::timesOf).orElseGet(Map::of),
                entryRecordRepository.findEnteredSessionIds(ticketIds));
    }

    private static Map<Long, SessionTimes> timesOf(EventSchedule schedule) {
        return schedule.sessions().stream().collect(Collectors.toMap(session -> session.id().orElseThrow(), schedule::timesOf));
    }

    /**
     * 읽은 티켓.
     *
     * @param tickets           초대권 id로 찾는 티켓 — 순번 순
     * @param destinations      티켓 id로 찾는 자리와 회차
     * @param sessionTimes      지금 행사에 있는 회차의 시각. 살아 있는 티켓의 회차는 지울 수 없어 모두 들어 있다
     * @param enteredSessionIds 티켓마다 입장한 회차. 들어간 적 없는 티켓은 없다
     */
    record Shown(Map<Long, List<Ticket>> tickets, Map<Long, TicketDestination> destinations, Map<Long, SessionTimes> sessionTimes,
            Map<Long, Set<Long>> enteredSessionIds) {

        List<Ticket> of(long invitationId) {
            return tickets.get(invitationId);
        }

        String zoneNameOf(Ticket ticket) {
            return destinationOf(ticket).zoneName().value();
        }

        /** "1층 2열 1번". 수량형이면 짧은 티켓 번호. */
        String placeOf(Ticket ticket) {
            return destinationOf(ticket).seatLabel().map(SeatLabel::value).orElseGet(() -> ticket.number().shortValue());
        }

        /** "R석 2열 1번", "스탠딩A · 0091-1". */
        String labelOf(Ticket ticket) {
            return ticket.label(destinationOf(ticket).zoneName(), destinationOf(ticket).seatLabel()).value();
        }

        TicketDisplay displayOf(Ticket ticket, Instant now) {
            return ticket.display(sessionTimes, !enteredSessionIdsOf(ticket).isEmpty(), now);
        }

        Set<Long> enteredSessionIdsOf(Ticket ticket) {
            return enteredSessionIds.getOrDefault(ticket.id().orElseThrow(), Set.of());
        }

        /** 초대권의 티켓은 모두 같은 회차를 가리킨다. */
        List<InvitationSessionResult> sessionsOf(long invitationId) {
            return destinationOf(of(invitationId).getFirst()).sessions().stream()
                    .map(session -> new InvitationSessionResult(session.sessionId(), session.date(), session.startTime(), session.endTime(),
                            session.cancelled()))
                    .toList();
        }

        private TicketDestination destinationOf(Ticket ticket) {
            return destinations.get(ticket.id().orElseThrow());
        }
    }
}
