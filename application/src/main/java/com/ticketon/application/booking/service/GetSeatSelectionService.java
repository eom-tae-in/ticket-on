package com.ticketon.application.booking.service;

import com.ticketon.application.booking.port.in.GetSeatSelectionQuery;
import com.ticketon.application.booking.port.in.GetSeatSelectionUseCase;
import com.ticketon.application.booking.port.in.SeatSelectionResult;
import com.ticketon.application.booking.port.in.SeatSelectionResult.SeatChoiceState;
import com.ticketon.application.inventory.port.out.InventoryRepository;
import com.ticketon.application.pricing.port.out.EarlyBirdRepository;
import com.ticketon.domain.booking.BookingSelection;
import com.ticketon.domain.booking.SeatHold;
import com.ticketon.domain.event.CanvasPoint;
import com.ticketon.domain.event.Seat;
import com.ticketon.domain.event.SeatBlock;
import com.ticketon.domain.event.Zone;
import com.ticketon.domain.event.ZoneKind;
import com.ticketon.domain.inventory.SeatStock;
import com.ticketon.domain.inventory.SessionInventory;
import com.ticketon.domain.pricing.EarlyBirds;
import com.ticketon.domain.pricing.Money;
import com.ticketon.domain.pricing.TicketProduct;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 좌석(매수) 선택 화면 조회 — 도면 · 재고 · 조기예매를 스냅숏 하나로 읽는다(REPEATABLE READ). 잠그지 않아 보는 동안 다른 관객이 좌석을 잡을 수 있다 —
 * 그때는 누르는 순간 막힌다.
 */
@Service
public class GetSeatSelectionService implements GetSeatSelectionUseCase {

    private final OwnSeatHoldReader ownSeatHoldReader;
    private final EventForSaleReader eventForSaleReader;
    private final InventoryRepository inventoryRepository;
    private final EarlyBirdRepository earlyBirdRepository;
    private final Clock clock;

    GetSeatSelectionService(OwnSeatHoldReader ownSeatHoldReader, EventForSaleReader eventForSaleReader, InventoryRepository inventoryRepository,
            EarlyBirdRepository earlyBirdRepository, Clock clock) {
        this.ownSeatHoldReader = ownSeatHoldReader;
        this.eventForSaleReader = eventForSaleReader;
        this.inventoryRepository = inventoryRepository;
        this.earlyBirdRepository = earlyBirdRepository;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public SeatSelectionResult get(GetSeatSelectionQuery query) {
        SeatHold hold = ownSeatHoldReader.read(query.account(), query.holdId());
        Instant now = clock.instant();
        hold.requireActiveAt(now);
        EventForSale sale = eventForSaleReader.read(hold.eventId());
        BookingSelection selection = sale.selectionOf(hold);
        List<SessionInventory> inventories = hold.sessionIds().stream().map(inventoryRepository::findBySessionId).toList();
        EarlyBirds earlyBirds = earlyBirdRepository.findByEventId(hold.eventId());

        List<SeatSelectionResult.ZoneChoice> zones = sale.floorPlan().zones().stream()
                .filter(zone -> sellsZone(selection, zone))
                .map(zone -> zone(zone, sale, selection, inventories, earlyBirds, now))
                .toList();
        List<SeatSelectionResult.Block> blocks = selection instanceof BookingSelection.Bundle ? List.of()
                : sale.floorPlan().blocks().stream().map(block -> block(block, inventories.getFirst(), hold)).toList();
        return new SeatSelectionResult(sale.floorPlan().stagePosition().map(GetSeatSelectionService::point).orElse(null), zones, blocks,
                hold.timeLeftAt(now).toSeconds());
    }

    private static boolean sellsZone(BookingSelection selection, Zone zone) {
        return switch (selection) {
            case BookingSelection.SingleSession _ -> true;
            case BookingSelection.Bundle bundle -> bundle.product().terms().zoneIds().contains(zone.id().orElseThrow());
        };
    }

    private static SeatSelectionResult.ZoneChoice zone(Zone zone, EventForSale sale, BookingSelection selection,
            List<SessionInventory> inventories, EarlyBirds earlyBirds, Instant now) {
        long zoneId = zone.id().orElseThrow();
        Money regularPrice = sale.priceIn(zoneId, selection);
        TicketProduct product = switch (selection) {
            case BookingSelection.SingleSession _ -> TicketProduct.singleSession();
            case BookingSelection.Bundle bundle -> bundle.product().product();
        };
        Integer remaining = zone.kind() != ZoneKind.QUANTITY ? null
                : inventories.stream().mapToInt(inventory -> inventory.quantityZone(zoneId).remaining()).min().orElseThrow();
        return new SeatSelectionResult.ZoneChoice(zoneId, zone.kind(), zone.name().value(), zone.color().value(), regularPrice.won(),
                earlyBirds.currentPrice(zoneId, product, regularPrice, now).won(), remaining);
    }

    /** 팔지 않는 칸 — 꺼진 좌석과 구역에 배정하지 않은 좌석 — 은 뺀다. */
    private static SeatSelectionResult.Block block(SeatBlock block, SessionInventory inventory, SeatHold hold) {
        List<SeatSelectionResult.SeatChoice> seats = block.seats().stream()
                .filter(seat -> seat.isActive() && seat.zoneId().isPresent())
                .map(seat -> seat(seat, inventory.seat(seat.id().orElseThrow()), hold))
                .toList();
        return new SeatSelectionResult.Block(point(block.position()), block.angle().degrees(), block.size().rows(), block.size().columns(), seats);
    }

    private static SeatSelectionResult.SeatChoice seat(Seat seat, SeatStock stock, SeatHold hold) {
        SeatChoiceState state = stock.isAvailable() ? SeatChoiceState.AVAILABLE
                : stock.isHeldBy(hold.id().orElseThrow()) ? SeatChoiceState.MINE : SeatChoiceState.UNAVAILABLE;
        return new SeatSelectionResult.SeatChoice(seat.id().orElseThrow(), seat.number().row(), seat.number().number(),
                seat.zoneId().orElseThrow(), seat.attribute(), state);
    }

    private static SeatSelectionResult.Point point(CanvasPoint point) {
        return new SeatSelectionResult.Point(point.x(), point.y());
    }
}
