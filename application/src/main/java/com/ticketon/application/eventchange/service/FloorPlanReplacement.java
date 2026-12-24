package com.ticketon.application.eventchange.service;

import com.ticketon.application.booking.port.out.BookingRepository;
import com.ticketon.application.event.port.out.EventRepository;
import com.ticketon.application.event.port.out.FloorPlanRepository;
import com.ticketon.application.eventchange.port.in.NewFloorPlanResult.SeatChoice;
import com.ticketon.application.eventchange.port.in.NewFloorPlanResult.ZoneSeats;
import com.ticketon.application.eventchange.port.in.ReassignmentResult;
import com.ticketon.application.eventchange.port.in.ReassignmentResult.ReassignedGroup;
import com.ticketon.application.eventchange.port.in.ReassignmentResult.ReassignedSeat;
import com.ticketon.application.eventchange.port.in.ReassignmentResult.SeatShortage;
import com.ticketon.application.eventchange.port.out.FloorPlanDraftRepository;
import com.ticketon.application.inventory.port.out.InventoryRepository;
import com.ticketon.application.ticket.port.out.TicketRepository;
import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.event.EventSchedule;
import com.ticketon.domain.event.FloorPlan;
import com.ticketon.domain.event.Seat;
import com.ticketon.domain.event.SeatNumber;
import com.ticketon.domain.event.Zone;
import com.ticketon.domain.eventchange.EventChangeErrorCode;
import com.ticketon.domain.eventchange.EventChangeRequest;
import com.ticketon.domain.eventchange.NewFloorPlan;
import com.ticketon.domain.eventchange.SeatReassignment;
import com.ticketon.domain.eventchange.SeatReassignmentPlan;
import com.ticketon.domain.eventchange.SessionMove.DateAndTime;
import com.ticketon.domain.ticket.Ticket;
import com.ticketon.domain.ticket.TicketParent;
import com.ticketon.domain.ticket.TicketParentKind;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.LongFunction;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.stereotype.Component;

/** 배치가 다른 곳으로 옮길 때 재배정 안을 만들고, 승인하면 도면 · 티켓의 좌석 · 재고를 함께 바꾼다(docs/04 "배치가 다르면"). */
@Component
class FloorPlanReplacement {

    private final EventRepository eventRepository;
    private final FloorPlanRepository floorPlanRepository;
    private final TicketRepository ticketRepository;
    private final BookingRepository bookingRepository;
    private final InventoryRepository inventoryRepository;
    private final FloorPlanDraftRepository draftRepository;

    FloorPlanReplacement(EventRepository eventRepository, FloorPlanRepository floorPlanRepository, TicketRepository ticketRepository,
            BookingRepository bookingRepository, InventoryRepository inventoryRepository, FloorPlanDraftRepository draftRepository) {
        this.eventRepository = eventRepository;
        this.floorPlanRepository = floorPlanRepository;
        this.ticketRepository = ticketRepository;
        this.bookingRepository = bookingRepository;
        this.inventoryRepository = inventoryRepository;
        this.draftRepository = draftRepository;
    }

    /**
     * 재배정 안과 그것을 만든 도면.
     *
     * @param tickets 옮길 티켓 — id로 찾는다
     */
    record Proposal(FloorPlan current, FloorPlan drawn, Map<Long, Ticket> tickets, SeatReassignmentPlan plan) {
    }

    /** @throws RuleViolationException 구역이 다르면({@link EventChangeErrorCode#NEW_FLOOR_PLAN_ZONES_DIFFER}) */
    Proposal propose(EventSchedule schedule, long draftEventId, Map<Long, Long> chosen) {
        return propose(floorPlanRepository.findByEventId(schedule.eventId()), draftEventId, seatedTickets(schedule), chosen);
    }

    private Proposal propose(FloorPlan current, long draftEventId, List<Ticket> tickets, Map<Long, Long> chosen) {
        FloorPlan drawn = floorPlanRepository.findByEventId(draftEventId);
        if (!current.hasSameZonesAs(drawn)) {
            throw new RuleViolationException(EventChangeErrorCode.NEW_FLOOR_PLAN_ZONES_DIFFER, "행사 " + current.eventId());
        }
        return new Proposal(current, drawn, tickets.stream().collect(Collectors.toMap(ticket -> ticket.id().orElseThrow(), ticket -> ticket)),
                SeatReassignmentPlan.of(current, drawn, tickets, chosen));
    }

    /** 취소하지 않은 회차의, 좌석이 있는 유효한 티켓 — 예매와 초대권 모두. */
    private List<Ticket> seatedTickets(EventSchedule schedule) {
        Set<Long> sessionIds = openSessionIds(schedule);
        return Stream.of(TicketParentKind.values())
                .flatMap(kind -> ticketRepository.findByParents(kind, ticketRepository.findParentIdsWithLiveTicketIn(kind, sessionIds)).stream())
                .filter(FloorPlanReplacement::isSeated).toList();
    }

    private List<Ticket> lockSeatedTickets(EventSchedule schedule) {
        Set<Long> sessionIds = openSessionIds(schedule);
        List<Ticket> tickets = new ArrayList<>();
        for (long bookingId : ticketRepository.findParentIdsWithLiveTicketIn(TicketParentKind.BOOKING, sessionIds)) {
            bookingRepository.findByIdForUpdate(bookingId).orElseThrow();
            tickets.addAll(ticketRepository.findByParentForUpdate(TicketParentKind.BOOKING, bookingId));
        }
        for (long invitationId : ticketRepository.findParentIdsWithLiveTicketIn(TicketParentKind.INVITATION, sessionIds)) {
            tickets.addAll(ticketRepository.findByParentForUpdate(TicketParentKind.INVITATION, invitationId));
        }
        return tickets.stream().filter(FloorPlanReplacement::isSeated).toList();
    }

    private static boolean isSeated(Ticket ticket) {
        return ticket.seatId().isPresent() && !ticket.isCancelled();
    }

    private static Set<Long> openSessionIds(EventSchedule schedule) {
        return schedule.sessions().stream().filter(session -> !session.isCancelled()).map(session -> session.id().orElseThrow())
                .collect(Collectors.toSet());
    }

    /**
     * 승인한 새 도면으로 바꾼다. 행사 줄과 회차 줄을 잠근 뒤에 부른다. 신청한 뒤에 팔린 표도 같은 규칙으로 앉힌다.
     *
     * @return 티켓마다 바뀐 자리 — "R석 1열 1번 → R석 2열 3번"
     * @throws RuleViolationException 신청한 뒤에 도면이 바뀌었거나, 그사이 팔린 표까지 앉힐 자리가 모자라면 — 관리자는 반려한다
     */
    Map<Long, String> apply(EventChangeRequest request, NewFloorPlan newFloorPlan, EventSchedule schedule, Instant now) {
        long eventId = request.eventId();
        if (eventRepository.findById(newFloorPlan.draftEventId()).orElseThrow().lastModifiedAt().isAfter(request.requestedAt())) {
            throw new RuleViolationException(EventChangeErrorCode.NEW_FLOOR_PLAN_EDITED, "신청 " + request.id().orElseThrow());
        }
        FloorPlan floorPlan = floorPlanRepository.findByEventId(eventId);
        List<Ticket> tickets = lockSeatedTickets(schedule);
        Proposal proposal = propose(floorPlan, newFloorPlan.draftEventId(), tickets, newFloorPlan.seatOfTicket());
        List<SeatReassignment> planned = proposal.plan().requireEnoughSeats().assignments();
        Map<Long, String> oldSeats = planned.stream().collect(Collectors.toMap(SeatReassignment::ticketId,
                moved -> seatText(floorPlan, proposal.tickets().get(moved.ticketId()).zoneId(), moved.oldSeatId())));

        floorPlan.replaceBlocksWith(proposal.drawn());
        FloorPlan replaced = floorPlanRepository.save(floorPlan, now);
        Map<Long, Long> seatOfDrawn = savedSeats(proposal.drawn(), replaced);
        List<SeatReassignment> moved = planned.stream()
                .map(seat -> new SeatReassignment(seat.ticketId(), seat.oldSeatId(), seatOfDrawn.get(seat.newSeatId()))).toList();
        Map<Long, Long> newSeatOfTickets = moved.stream().collect(Collectors.toMap(SeatReassignment::ticketId, SeatReassignment::newSeatId));
        inventoryRepository.replaceSeats(eventId, inventoryRepository.findByEventId(eventId)
                .replaceSeats(seatOfDrawn.values(), newSeatOfTickets));
        for (Ticket ticket : tickets) {
            ticket.moveToSeat(newSeatOfTickets.get(ticket.id().orElseThrow()));
            ticketRepository.update(ticket);
        }
        draftRepository.addReassignments(eventId, request.id().orElseThrow(), moved);
        return moved.stream().collect(Collectors.toMap(SeatReassignment::ticketId, seat -> oldSeats.get(seat.ticketId()) + " → "
                + seatText(replaced, proposal.tickets().get(seat.ticketId()).zoneId(), seat.newSeatId())));
    }

    private static String seatText(FloorPlan floorPlan, long zoneId, long seatId) {
        return floorPlan.zone(zoneId).name().value() + " " + floorPlan.labelOf(seatId).value();
    }

    /** 초안의 좌석 → 저장한 도면의 좌석. 블록 이름과 좌석 번호로 짝짓는다. */
    private static Map<Long, Long> savedSeats(FloorPlan drawn, FloorPlan saved) {
        Map<SeatKey, Long> savedIds = seatIdsByKey(saved);
        Map<Long, Long> savedOf = new HashMap<>();
        seatIdsByKey(drawn).forEach((key, seatId) -> savedOf.put(seatId, savedIds.get(key)));
        return savedOf;
    }

    private record SeatKey(String blockName, SeatNumber number) {
    }

    private static Map<SeatKey, Long> seatIdsByKey(FloorPlan floorPlan) {
        Map<SeatKey, Long> seatIds = new HashMap<>();
        floorPlan.blocks().forEach(block -> block.seats()
                .forEach(seat -> seatIds.put(new SeatKey(block.name().value(), seat.number()), seat.id().orElseThrow())));
        return seatIds;
    }

    /** 신청에 딸린 재배정 안 — 승인했으면 남긴 재배정표다. 신청한 뒤에 초안의 구역을 고쳐 안을 만들 수 없으면 비어 있다(승인하지 못하고 반려한다). */
    ReassignmentResult reassignmentOf(EventChangeRequest request, EventSchedule schedule) {
        if (request.newFloorPlan().isEmpty()) {
            return ReassignmentResult.none();
        }
        List<SeatReassignment> recorded = draftRepository.findReassignments(request.id().orElseThrow());
        if (recorded.isEmpty()) {
            NewFloorPlan newFloorPlan = request.newFloorPlan().get();
            FloorPlan drawn = floorPlanRepository.findByEventId(newFloorPlan.draftEventId());
            if (!floorPlanRepository.findByEventId(request.eventId()).hasSameZonesAs(drawn)) {
                return ReassignmentResult.none();
            }
            return resultOf(schedule, propose(schedule, newFloorPlan.draftEventId(), newFloorPlan.seatOfTicket()));
        }
        FloorPlan floorPlan = floorPlanRepository.findByEventId(request.eventId());
        Map<Long, Ticket> tickets = new HashMap<>();
        recorded.forEach(moved -> tickets.put(moved.ticketId(), ticketRepository.findById(moved.ticketId()).orElseThrow()));
        return new ReassignmentResult(groupsOf(schedule, tickets, recorded, floorPlan, floorPlan), List.of());
    }

    static ReassignmentResult resultOf(EventSchedule schedule, Proposal proposal) {
        return new ReassignmentResult(
                groupsOf(schedule, proposal.tickets(), proposal.plan().assignments(), proposal.current(), proposal.drawn()),
                proposal.plan().shortages().stream().map(shortage -> new SeatShortage(shortage.sessionId(),
                        DateAndTime.of(schedule, shortage.sessionId()), shortage.zone().value(), shortage.tickets(), shortage.seats())).toList());
    }

    private static List<ReassignedGroup> groupsOf(EventSchedule schedule, Map<Long, Ticket> tickets, List<SeatReassignment> moves,
            FloorPlan oldPlan, FloorPlan newPlan) {
        record Group(long sessionId, long zoneId, TicketParent parent) {
        }
        LongFunction<Ticket> ticketOf = tickets::get;
        Map<Group, List<SeatReassignment>> groups = moves.stream().collect(Collectors.groupingBy(moved -> {
            Ticket ticket = ticketOf.apply(moved.ticketId());
            return new Group(ticket.sessionIds().getFirst(), ticket.zoneId(), ticket.parent());
        }, LinkedHashMap::new, Collectors.toList()));
        return groups.entrySet().stream()
                .map(entry -> new ReassignedGroup(!entry.getKey().parent().isBooking(), entry.getKey().parent().number().shown(),
                        entry.getKey().sessionId(), DateAndTime.of(schedule, entry.getKey().sessionId()),
                        oldPlan.zone(entry.getKey().zoneId()).name().value(),
                        entry.getValue().stream().map(moved -> new ReassignedSeat(moved.ticketId(), oldPlan.labelOf(moved.oldSeatId()).value(),
                                moved.newSeatId(), newPlan.labelOf(moved.newSeatId()).value())).toList()))
                .sorted(Comparator.comparing(group -> schedule.timesOf(schedule.session(group.sessionId())).startsAt()))
                .toList();
    }

    /** 구역마다 고를 수 있는 새 좌석. */
    static List<ZoneSeats> seatsByZone(FloorPlan drawn) {
        return drawn.zones().stream().filter(Zone::takesSeats)
                .map(zone -> new ZoneSeats(zone.name().value(), drawn.seatsIn(zone.id().orElseThrow()).stream().map(Seat::id)
                        .map(id -> new SeatChoice(id.orElseThrow(), drawn.labelOf(id.orElseThrow()).value())).toList()))
                .toList();
    }
}
