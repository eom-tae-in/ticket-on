package com.ticketon.application.inventory.service;

import com.ticketon.application.event.port.out.EventRepository;
import com.ticketon.application.event.port.out.EventScheduleRepository;
import com.ticketon.application.event.port.out.FloorPlanRepository;
import com.ticketon.application.inventory.port.out.InventoryRepository;
import com.ticketon.domain.event.Event;
import com.ticketon.domain.event.SeatBlockAdded;
import com.ticketon.domain.event.SeatBlockRemoved;
import com.ticketon.domain.event.SeatsChanged;
import com.ticketon.domain.event.SessionAdded;
import com.ticketon.domain.event.SessionRemoved;
import com.ticketon.domain.event.SessionTimeChanged;
import com.ticketon.domain.event.ZoneAdded;
import com.ticketon.domain.event.ZoneCapacityChanged;
import com.ticketon.domain.event.ZoneKind;
import com.ticketon.domain.event.ZoneRemoved;
import com.ticketon.domain.inventory.EventInventory;
import com.ticketon.domain.inventory.SessionInventory;
import java.util.List;
import org.springframework.context.event.EventListener;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 행사(①)의 일정 · 도면이 바뀌었다는 알림을 듣고 회차마다의 재고를 만들고 고치고 뺀다 — 행사는 재고(②)를 부를 수 없어 알리기만 하고, 재고가 듣고
 * 처리한다(docs/16 "아래에서 위로 알려야 할 때"). 규칙은 {@link EventInventory}가 갖는다.
 * <ul>
 *   <li>회차가 생기면 지금 도면의 모든 좌석 · 수량형 구역으로 재고를 만들고, 좌석 · 구역이 생기면 지금 모든 회차에 더한다. 어느 쪽을 먼저 만들어도
 *       같은 재고가 된다.</li>
 *   <li>지울 때와 정원을 바꿀 때는 그 재고 줄을 잠그고 읽는다. 선점 · 티켓이 걸려 있으면 예외를 던져 발행한 편집이 함께 되돌려진다.</li>
 *   <li>지정형 구역의 추가 · 삭제에는 할 일이 없다 — 좌석 재고는 구역과 상관없이 좌석마다 있다.</li>
 * </ul>
 * <b>발행한 유스케이스의 트랜잭션 안에서 동기로 돈다</b>(도메인 이벤트 규약, #42) — 함께 커밋되거나 함께 되돌려진다. 발행한 흐름이 이미 행사 줄을
 * FOR UPDATE로 쥐고 있어 같은 행사의 회차와 좌석이 동시에 늘어나 서로를 놓치는 일이 없다.
 */
@Component
class InventoryFollowsEventEdits {

    private final InventoryRepository inventoryRepository;
    private final EventRepository eventRepository;
    private final EventScheduleRepository scheduleRepository;
    private final FloorPlanRepository floorPlanRepository;

    InventoryFollowsEventEdits(InventoryRepository inventoryRepository, EventRepository eventRepository,
            EventScheduleRepository scheduleRepository, FloorPlanRepository floorPlanRepository) {
        this.inventoryRepository = inventoryRepository;
        this.eventRepository = eventRepository;
        this.scheduleRepository = scheduleRepository;
        this.floorPlanRepository = floorPlanRepository;
    }

    @EventListener
    @Transactional(propagation = Propagation.MANDATORY)
    public void sessionAdded(SessionAdded notice) {
        SessionInventory added = EventInventory.of(notice.eventId(), List.of())
                .addSession(notice.sessionId(), floorPlanRepository.findByEventId(notice.eventId()));
        inventoryRepository.addSession(notice.eventId(), added);
    }

    @EventListener
    @Transactional(propagation = Propagation.MANDATORY)
    public void sessionRemoved(SessionRemoved notice) {
        SessionInventory removed = inventoryRepository.findSessionForUpdate(notice.eventId(), notice.sessionId())
                .removeSession(notice.sessionId());
        inventoryRepository.removeSession(removed);
    }

    @EventListener
    @Transactional(propagation = Propagation.MANDATORY)
    public void seatBlockAdded(SeatBlockAdded notice) {
        inventoryRepository.addSeats(notice.eventId(), sessionsWithoutStock(notice.eventId()).addSeats(notice.seatIds()));
    }

    @EventListener
    @Transactional(propagation = Propagation.MANDATORY)
    public void seatBlockRemoved(SeatBlockRemoved notice) {
        inventoryRepository.removeSeats(inventoryRepository.findSeatsForUpdate(notice.eventId(), notice.seatIds())
                .removeSeats(notice.seatIds()));
    }

    @EventListener
    @Transactional(propagation = Propagation.MANDATORY)
    public void seatsChanged(SeatsChanged notice) {
        inventoryRepository.findSeatsForUpdate(notice.eventId(), notice.seatIds()).requireSeatsChangeable(notice.seatIds());
    }

    @EventListener
    @Transactional(propagation = Propagation.MANDATORY)
    public void sessionTimeChanged(SessionTimeChanged notice) {
        inventoryRepository.findSessionForUpdate(notice.eventId(), notice.sessionId()).requireSessionTimeChangeable(notice.sessionId());
    }

    @EventListener
    @Transactional(propagation = Propagation.MANDATORY)
    public void zoneAdded(ZoneAdded notice) {
        if (notice.kind() == ZoneKind.QUANTITY) {
            inventoryRepository.addQuantityZones(notice.eventId(),
                    sessionsWithoutStock(notice.eventId()).addQuantityZone(notice.zoneId(), notice.capacity()));
        }
    }

    /** 가격이 같은 알림을 듣고 조기예매 줄을 잠그기 전에 먼저 돈다 — 관객의 선점이 재고 줄 → 조기예매 줄 순서로 잠그므로 거꾸로면 교착한다. */
    @EventListener
    @Order(Ordered.HIGHEST_PRECEDENCE)
    @Transactional(propagation = Propagation.MANDATORY)
    public void zoneRemoved(ZoneRemoved notice) {
        if (notice.kind() == ZoneKind.QUANTITY) {
            inventoryRepository.removeQuantityZones(inventoryRepository.findQuantityZoneForUpdate(notice.eventId(), notice.zoneId())
                    .removeQuantityZone(notice.zoneId()));
        }
    }

    @EventListener
    @Transactional(propagation = Propagation.MANDATORY)
    public void zoneCapacityChanged(ZoneCapacityChanged notice) {
        Event event = eventRepository.findById(notice.eventId())
                .orElseThrow(() -> new IllegalStateException("알림을 보낸 행사가 없습니다: " + notice.eventId()));
        EventInventory inventory = inventoryRepository.findQuantityZoneForUpdate(notice.eventId(), notice.zoneId());
        if (inventory.changeZoneCapacity(notice.zoneId(), notice.capacity(), event.hasBookingOpened())) {
            inventoryRepository.updateCapacities(inventory.sessions().stream()
                    .map(session -> session.quantityZone(notice.zoneId()))
                    .toList());
        }
    }

    /** 지금 일정의 모든 회차를 빈 재고로 담은 행사 재고 — 새 좌석 · 구역의 재고만 만들 때 쓴다. 이미 있는 재고를 읽지 않아도 된다. */
    private EventInventory sessionsWithoutStock(long eventId) {
        return EventInventory.of(eventId, scheduleRepository.findByEventId(eventId).stream()
                .flatMap(schedule -> schedule.sessions().stream())
                .map(session -> SessionInventory.restore(session.id().orElseThrow(), List.of(), List.of()))
                .toList());
    }
}
