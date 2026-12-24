package com.ticketon.application.inventory.service;

import com.ticketon.application.event.port.out.FloorPlanRepository;
import com.ticketon.application.inventory.port.in.StaffSeatsResult;
import com.ticketon.application.inventory.port.in.StaffSeatsResult.SessionStaffSeats;
import com.ticketon.application.inventory.port.in.StaffSeatsResult.ZoneStaffReservation;
import com.ticketon.application.inventory.port.out.InventoryRepository;
import com.ticketon.domain.event.EventSchedule;
import com.ticketon.domain.event.EventSession;
import com.ticketon.domain.event.FloorPlan;
import com.ticketon.domain.event.Seat;
import com.ticketon.domain.event.SeatBlock;
import com.ticketon.domain.event.TimedSessionTime;
import com.ticketon.domain.inventory.EventInventory;
import com.ticketon.domain.inventory.SeatStock;
import com.ticketon.domain.inventory.SessionInventory;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/** 회차별 관계자석을 재고와 도면에서 읽는다 — 보기와 바꾼 뒤의 응답이 같은 모양이 되게 한곳에 둔다. 부르는 유스케이스의 트랜잭션 안에서 돈다. */
@Component
class StaffSeatsReader {

    private final InventoryRepository inventoryRepository;
    private final FloorPlanRepository floorPlanRepository;

    StaffSeatsReader(InventoryRepository inventoryRepository, FloorPlanRepository floorPlanRepository) {
        this.inventoryRepository = inventoryRepository;
        this.floorPlanRepository = floorPlanRepository;
    }

    StaffSeatsResult read(EventSchedule schedule, Instant now) {
        FloorPlan floorPlan = floorPlanRepository.findByEventId(schedule.eventId());
        Set<Long> activeSeats = floorPlan.blocks().stream()
                .map(SeatBlock::seats)
                .flatMap(List::stream)
                .filter(Seat::isActive)
                .map(seat -> seat.id().orElseThrow())
                .collect(Collectors.toSet());
        EventInventory inventory = inventoryRepository.findByEventId(schedule.eventId());
        Map<Long, SessionInventory> bySession = inventory.sessions().stream()
                .collect(Collectors.toMap(SessionInventory::sessionId, Function.identity()));
        return new StaffSeatsResult(schedule.eventId(), schedule.unfinishedSessions(now).stream()
                .map(session -> of(schedule, session, bySession.get(session.id().orElseThrow()), activeSeats))
                .toList());
    }

    /** 좌석도 수량형 구역도 없는 행사의 회차는 재고 줄이 없다 — 빈 회차로 보인다. */
    private static SessionStaffSeats of(EventSchedule schedule, EventSession session, SessionInventory stock, Set<Long> activeSeats) {
        long sessionId = session.id().orElseThrow();
        List<SeatStock> seats = stock == null ? List.of()
                : stock.seats().stream().filter(seat -> activeSeats.contains(seat.seatId())).toList();
        return new SessionStaffSeats(sessionId, schedule.dateOf(sessionId).date(),
                session.time().map(TimedSessionTime::startTime).orElse(null),
                seatIds(seats, SeatStock::isExcluded),
                seatIds(seats, SeatStock::isInvited),
                seatIds(seats, seat -> seat.exclusionRejection().isPresent()),
                stock == null ? List.of() : stock.quantityZones().stream()
                        .map(zone -> new ZoneStaffReservation(zone.zoneId(), zone.staffReservedCount(), zone.invitedCount(), zone.remaining()))
                        .toList());
    }

    private static List<Long> seatIds(List<SeatStock> seats, Predicate<SeatStock> filter) {
        return seats.stream().filter(filter).map(SeatStock::seatId).toList();
    }
}
