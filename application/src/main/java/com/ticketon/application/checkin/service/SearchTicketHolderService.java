package com.ticketon.application.checkin.service;

import com.ticketon.application.checkin.port.in.ManualSearchResult;
import com.ticketon.application.checkin.port.in.ManualSearchResult.FoundTicket;
import com.ticketon.application.checkin.port.in.SearchTicketHolderCommand;
import com.ticketon.application.checkin.port.in.SearchTicketHolderUseCase;
import com.ticketon.application.checkin.port.out.EntryRecordRepository;
import com.ticketon.application.checkin.port.out.TicketHolderSearch;
import com.ticketon.application.event.port.out.FloorPlanRepository;
import com.ticketon.application.ticket.port.out.TicketRepository;
import com.ticketon.common.KoreanTime;
import com.ticketon.domain.account.PhoneNumber;
import com.ticketon.domain.checkin.CheckinTicketFace;
import com.ticketon.domain.checkin.EntryJudge;
import com.ticketon.domain.checkin.ManualSearchStep;
import com.ticketon.domain.event.FloorPlan;
import com.ticketon.domain.ticket.Ticket;
import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.ToLongFunction;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SearchTicketHolderService implements SearchTicketHolderUseCase {

    private final CheckinDesks desks;
    private final TicketHolderSearch ticketHolderSearch;
    private final TicketRepository ticketRepository;
    private final EntryRecordRepository entryRecordRepository;
    private final FloorPlanRepository floorPlanRepository;
    private final Clock clock;

    SearchTicketHolderService(CheckinDesks desks, TicketHolderSearch ticketHolderSearch, TicketRepository ticketRepository,
            EntryRecordRepository entryRecordRepository, FloorPlanRepository floorPlanRepository, Clock clock) {
        this.desks = desks;
        this.ticketHolderSearch = ticketHolderSearch;
        this.ticketRepository = ticketRepository;
        this.entryRecordRepository = entryRecordRepository;
        this.floorPlanRepository = floorPlanRepository;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public ManualSearchResult search(SearchTicketHolderCommand command) {
        CheckinDesk desk = desks.open(command.device());
        if (command.phoneNumber() != null) {
            List<FoundTicket> tickets = ticketsOf(desk, command.phoneNumber());
            return new ManualSearchResult(tickets.isEmpty() ? ManualSearchStep.NOT_FOUND : ManualSearchStep.FOUND, tickets);
        }
        Set<PhoneNumber> people = ticketHolderSearch.findPhoneNumbers(desk.eventId(), command.name(), command.lastFourDigits());
        ManualSearchStep step = ManualSearchStep.afterNameSearch(people.size());
        return new ManualSearchResult(step, step == ManualSearchStep.FOUND ? ticketsOf(desk, people.iterator().next()) : List.of());
    }

    /** 그 사람의 표 전부 — 오늘 들어갈 표를 앞에 둔다. */
    private List<FoundTicket> ticketsOf(CheckinDesk desk, PhoneNumber phoneNumber) {
        List<Long> ticketIds = ticketHolderSearch.findTicketIds(desk.eventId(), phoneNumber);
        if (ticketIds.isEmpty()) {
            return List.of();
        }
        Instant now = clock.instant();
        EntryJudge judge = new EntryJudge(desk.event(), desk.schedule());
        FloorPlan floorPlan = floorPlanRepository.findByEventId(desk.eventId());
        Map<Long, Set<Long>> entered = entryRecordRepository.findEnteredSessionIds(ticketIds);
        ToLongFunction<Ticket> sessionOf = ticket -> judge.sessionToEnter(ticket, now).id().orElseThrow();
        Function<Ticket, Boolean> notToday = ticket -> !desk.schedule().dateOf(sessionOf.applyAsLong(ticket)).date().equals(KoreanTime.toDate(now));
        return ticketIds.stream()
                .map(ticketId -> ticketRepository.findById(ticketId).orElseThrow())
                .sorted(Comparator.comparing(notToday))
                .map(ticket -> {
                    long ticketId = ticket.id().orElseThrow();
                    long sessionId = sessionOf.applyAsLong(ticket);
                    CheckinTicketFace face = TicketGate.faceOf(desk, ticket, sessionId, floorPlan);
                    return new FoundTicket(ticketId, ticket.number().value(), face.headline(), face.detail(),
                            entered.getOrDefault(ticketId, Set.of()).contains(sessionId));
                })
                .toList();
    }
}
