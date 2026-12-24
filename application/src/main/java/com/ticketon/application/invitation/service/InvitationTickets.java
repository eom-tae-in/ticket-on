package com.ticketon.application.invitation.service;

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
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/** 초대권의 티켓을 화면에 보일 자리 · 회차와 함께 읽는다. 회수한 뒤 행사에서 지운 좌석 · 회차도 원래대로 보인다. */
@Component
class InvitationTickets {

    private final TicketRepository ticketRepository;
    private final TicketDestinationQueryPort destinationQueryPort;
    private final EventScheduleRepository scheduleRepository;

    InvitationTickets(TicketRepository ticketRepository, TicketDestinationQueryPort destinationQueryPort,
            EventScheduleRepository scheduleRepository) {
        this.ticketRepository = ticketRepository;
        this.destinationQueryPort = destinationQueryPort;
        this.scheduleRepository = scheduleRepository;
    }

    /** 한 행사의 초대권들의 티켓. */
    Shown read(long eventId, List<Long> invitationIds) {
        List<Ticket> tickets = ticketRepository.findByParents(TicketParentKind.INVITATION, invitationIds);
        return new Shown(tickets.stream().collect(Collectors.groupingBy(ticket -> ticket.parent().id())),
                destinationQueryPort.findByTicketIds(tickets.stream().map(ticket -> ticket.id().orElseThrow()).toList()),
                scheduleRepository.findByEventId(eventId).map(InvitationTickets::timesOf).orElseGet(Map::of));
    }

    private static Map<Long, SessionTimes> timesOf(EventSchedule schedule) {
        return schedule.sessions().stream().collect(Collectors.toMap(session -> session.id().orElseThrow(), schedule::timesOf));
    }

    /**
     * 읽은 티켓.
     *
     * @param tickets      초대권 id로 찾는 티켓 — 순번 순
     * @param destinations 티켓 id로 찾는 자리와 회차
     * @param sessionTimes 지금 행사에 있는 회차의 시각. 살아 있는 티켓의 회차는 지울 수 없어 모두 들어 있다
     */
    record Shown(Map<Long, List<Ticket>> tickets, Map<Long, TicketDestination> destinations, Map<Long, SessionTimes> sessionTimes) {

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

        /** 입장 기록은 아직 없어(#92) 입장 완료는 나오지 않는다. */
        TicketDisplay displayOf(Ticket ticket, Instant now) {
            return ticket.display(sessionTimes, false, now);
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
