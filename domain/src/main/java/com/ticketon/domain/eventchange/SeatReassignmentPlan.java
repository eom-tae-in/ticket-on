package com.ticketon.domain.eventchange;

import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.event.FloorPlan;
import com.ticketon.domain.event.Seat;
import com.ticketon.domain.event.SeatBlock;
import com.ticketon.domain.event.Zone;
import com.ticketon.domain.event.ZoneName;
import com.ticketon.domain.invitation.AdjacentSeats;
import com.ticketon.domain.ticket.Ticket;
import com.ticketon.domain.ticket.TicketParent;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * 좌석이 있는 티켓을 새 도면에 옮기는 안(docs/04 "재배정 규칙"). 구역은 그대로이고, 같은 예매 건(초대권은 같은 초대권)은 붙여서, 원래 앞자리였던 사람부터 새
 * 앞자리에 앉힌다. 앞자리는 블록 순서, 그다음 열, 그다음 번호다.
 * <p>
 * 일행은 한 열에 이어진 가장 앞자리에 두고, 그런 자리가 없으면 앞뒤 두 열로, 그것도 없으면 남은 앞자리부터 나눠 앉힌다. 붙은 자리가 없다고 신청을 막으면
 * 모두 환불해야 하므로 나눠 앉히고 주최자가 조정한다.
 *
 * @param assignments 옮길 자리 — 원래 앞자리 순. 자리가 모자란 구역의 티켓은 들어 있지 않다
 * @param shortages   자리가 모자란 회차와 구역
 */
public record SeatReassignmentPlan(List<SeatReassignment> assignments, List<Shortage> shortages) {

    public SeatReassignmentPlan {
        assignments = List.copyOf(assignments);
        shortages = List.copyOf(shortages);
    }

    /**
     * 자리가 모자란 곳.
     *
     * @param tickets 그 회차 · 구역의 티켓 수(예매 + 초대권)
     * @param seats   새 도면에서 그 구역의 좌석 수
     */
    public record Shortage(long sessionId, ZoneName zone, int tickets, int seats) {
    }

    private record Place(long sessionId, long zoneId) {
    }

    /**
     * 안을 만든다.
     *
     * @param current 지금 도면
     * @param drawn   새로 그린 도면 — 구역이 같다({@link FloorPlan#hasSameZonesAs})
     * @param tickets 좌석이 있고 취소되지 않은 티켓
     * @param chosen  이미 정한 자리(티켓 → 새 도면의 좌석). 쓸 수 없게 된 것은 버리고 다시 정한다
     */
    public static SeatReassignmentPlan of(FloorPlan current, FloorPlan drawn, Collection<Ticket> tickets, Map<Long, Long> chosen) {
        Map<Long, Integer> oldOrder = frontOrder(current);
        Map<Long, Integer> newOrder = frontOrder(drawn);
        Map<Place, List<Ticket>> byPlace = tickets.stream()
                .sorted(Comparator.comparing((Ticket ticket) -> oldOrder.get(seatOf(ticket))))
                .collect(Collectors.groupingBy(ticket -> new Place(ticket.sessionIds().getFirst(), ticket.zoneId()), LinkedHashMap::new,
                        Collectors.toList()));
        List<SeatReassignment> assignments = new ArrayList<>();
        List<Shortage> shortages = new ArrayList<>();
        byPlace.forEach((place, placed) -> {
            ZoneName zone = current.zone(place.zoneId()).name();
            Set<Long> free = seatIdsIn(drawn, zone);
            if (placed.size() > free.size()) {
                shortages.add(new Shortage(place.sessionId(), zone, placed.size(), free.size()));
                return;
            }
            Map<Long, Long> seatOfTicket = new HashMap<>();
            for (Ticket ticket : placed) {
                Long seatId = chosen.get(idOf(ticket));
                if (seatId != null && free.remove(seatId)) {
                    seatOfTicket.put(idOf(ticket), seatId);
                }
            }
            Map<TicketParent, List<Ticket>> groups = placed.stream().filter(ticket -> !seatOfTicket.containsKey(idOf(ticket)))
                    .collect(Collectors.groupingBy(Ticket::parent, LinkedHashMap::new, Collectors.toList()));
            groups.values().forEach(group -> {
                List<Long> seatIds = seatsFor(drawn, free, group.size(), newOrder);
                for (int index = 0; index < group.size(); index++) {
                    seatOfTicket.put(idOf(group.get(index)), seatIds.get(index));
                }
                seatIds.forEach(free::remove);
            });
            placed.forEach(ticket -> assignments.add(new SeatReassignment(idOf(ticket), seatOf(ticket), seatOfTicket.get(idOf(ticket)))));
        });
        return new SeatReassignmentPlan(assignments, shortages);
    }

    /** @throws RuleViolationException 자리가 모자란 곳이 있으면({@link EventChangeErrorCode#NEW_FLOOR_PLAN_SHORT_OF_SEATS}) */
    public SeatReassignmentPlan requireEnoughSeats() {
        if (!shortages.isEmpty()) {
            throw new RuleViolationException(EventChangeErrorCode.NEW_FLOOR_PLAN_SHORT_OF_SEATS, shortages.toString());
        }
        return this;
    }

    /**
     * 주최자가 조정한 자리가 모두 그대로 들어갔는지 — 구역 밖의 좌석, 꺼진 좌석, 둘이 고른 좌석, 그사이 취소된 티켓이면 어긋난다.
     *
     * @throws RuleViolationException 하나라도 어긋나면({@link EventChangeErrorCode#REASSIGNED_SEAT_NOT_USABLE})
     */
    public SeatReassignmentPlan requireKept(Map<Long, Long> chosen) {
        Map<Long, Long> planned = seatOfTicket();
        chosen.forEach((ticketId, seatId) -> {
            if (!seatId.equals(planned.get(ticketId))) {
                throw new RuleViolationException(EventChangeErrorCode.REASSIGNED_SEAT_NOT_USABLE, "티켓 " + ticketId + ", 좌석 " + seatId);
            }
        });
        return this;
    }

    /** 티켓 → 새 도면의 좌석. */
    public Map<Long, Long> seatOfTicket() {
        return assignments.stream().collect(Collectors.toMap(SeatReassignment::ticketId, SeatReassignment::newSeatId));
    }

    private static List<Long> seatsFor(FloorPlan drawn, Set<Long> free, int count, Map<Long, Integer> order) {
        return inFrontmostRow(drawn, free, count)
                .or(() -> AdjacentSeats.recommend(drawn, free, count).map(AdjacentSeats::seatIds))
                .orElseGet(() -> free.stream().sorted(Comparator.comparing(order::get)).limit(count).toList());
    }

    /** 가장 앞의, 같은 열에서 번호가 이어지는 자리. */
    private static Optional<List<Long>> inFrontmostRow(FloorPlan drawn, Set<Long> free, int count) {
        for (SeatBlock block : drawn.blocks()) {
            Map<Integer, List<Seat>> rows = block.seats().stream().filter(seat -> free.contains(seat.id().orElseThrow()))
                    .collect(Collectors.groupingBy(seat -> seat.number().row(), TreeMap::new, Collectors.toList()));
            for (List<Seat> row : rows.values()) {
                row.sort(Comparator.comparingInt(seat -> seat.number().number()));
                for (int start = 0; start + count <= row.size(); start++) {
                    if (row.get(start + count - 1).number().number() - row.get(start).number().number() == count - 1) {
                        return Optional.of(row.subList(start, start + count).stream().map(seat -> seat.id().orElseThrow()).toList());
                    }
                }
            }
        }
        return Optional.empty();
    }

    private static Map<Long, Integer> frontOrder(FloorPlan floorPlan) {
        Map<Long, Integer> order = new HashMap<>();
        for (SeatBlock block : floorPlan.blocks()) {
            block.seats().stream()
                    .sorted(Comparator.comparingInt((Seat seat) -> seat.number().row()).thenComparingInt(seat -> seat.number().number()))
                    .forEach(seat -> order.put(seat.id().orElseThrow(), order.size()));
        }
        return order;
    }

    private static Set<Long> seatIdsIn(FloorPlan drawn, ZoneName name) {
        long zoneId = drawn.zones().stream().filter(zone -> zone.name().equals(name)).map(Zone::id).findFirst().orElseThrow().orElseThrow();
        return drawn.seatsIn(zoneId).stream().map(seat -> seat.id().orElseThrow()).collect(Collectors.toCollection(HashSet::new));
    }

    private static long idOf(Ticket ticket) {
        return ticket.id().orElseThrow();
    }

    private static long seatOf(Ticket ticket) {
        return ticket.seatId().orElseThrow();
    }
}
