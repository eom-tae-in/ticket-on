package com.ticketon.application.invitation.service;

import com.ticketon.application.inventory.port.out.InventoryRepository;
import com.ticketon.domain.event.Seat;
import com.ticketon.domain.event.SessionStatus;
import com.ticketon.domain.event.Zone;
import com.ticketon.domain.inventory.QuantityZoneStock;
import com.ticketon.domain.inventory.SeatStock;
import com.ticketon.domain.inventory.SessionInventory;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/**
 * 지금 초대에 쓸 수 있는 자리 — 재고가 초대권을 받아 주는 자리({@link SeatStock#acceptsInvitation}, {@link QuantityZoneStock#invitableCount})
 * 가운데 도면에서 켜져 있고 구역이 있는 것. 잠그지 않고 읽으므로 발권할 때 다시 본다.
 */
@Component
class InvitableStock {

    private final InventoryRepository inventoryRepository;

    InvitableStock(InventoryRepository inventoryRepository) {
        this.inventoryRepository = inventoryRepository;
    }

    /** @param zoneId 그 구역의 좌석만. 비어 있으면 모든 구역 */
    Set<Long> seatIds(InvitationEvent target, long sessionId, OptionalLong zoneId, Instant now) {
        SessionStatus status = target.statusOf(sessionId, now);
        Set<Long> accepting = inventoryRepository.findBySessionId(sessionId).seats().stream()
                .filter(stock -> stock.acceptsInvitation(status))
                .map(SeatStock::seatId)
                .collect(Collectors.toSet());
        return target.floorPlan().blocks().stream()
                .flatMap(block -> block.seats().stream())
                .filter(seat -> InvitationEvent.isInvitable(seat) && (zoneId.isEmpty() || seat.zoneId().equals(zoneId)))
                .map(Seat::id)
                .map(OptionalLong::getAsLong)
                .filter(accepting::contains)
                .collect(Collectors.toSet());
    }

    /** 수량형 구역마다 고른 회차 모두에 초대할 수 있는 사람 수 — 회차마다 남은 수 가운데 가장 적은 수. */
    Map<Long, Integer> headcounts(InvitationEvent target, List<Long> sessionIds, Instant now) {
        List<SessionInventory> inventories = sessionIds.stream().map(inventoryRepository::findBySessionId).toList();
        return target.floorPlan().zones().stream()
                .filter(zone -> !zone.takesSeats())
                .map(Zone::id)
                .map(OptionalLong::getAsLong)
                .collect(Collectors.toMap(Function.identity(), zoneId -> inventories.stream()
                        .mapToInt(inventory -> inventory.quantityZone(zoneId).invitableCount(target.statusOf(inventory.sessionId(), now)))
                        .min().orElse(0)));
    }
}
