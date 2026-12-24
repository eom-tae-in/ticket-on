package com.ticketon.application.inventory.port.out;

import com.ticketon.application.event.port.out.EventRepository;
import com.ticketon.domain.inventory.EventInventory;
import com.ticketon.domain.inventory.QuantityZoneStock;
import com.ticketon.domain.inventory.SeatStock;
import com.ticketon.domain.inventory.SessionInventory;
import java.util.List;

/**
 * 재고 저장소 — 나가는 포트. 회차 × 좌석, 회차 × 수량형 구역의 줄을 읽고, 회차 · 도면이 바뀔 때 만들고 고치고 지운다. 관객의 선점이 자리를 잡고
 * 푸는 일은 조건부 갱신이라 따로 둔다({@link SeatHoldingPort}).
 * <p>
 * <b>필요한 줄만 읽는다.</b> 8회차 × 1,000석이면 좌석 재고가 8,000줄이라, 회차 하나나 구역 하나를 고치는 흐름은 그 줄만 담은 재고를 읽는다.
 * <p>
 * <b>잠금 — 행사 줄 다음이다.</b> 회차 · 도면을 고치는 흐름은 먼저 행사 줄을 FOR UPDATE로 잠근다({@link EventRepository#findByIdForUpdate}). 관객의
 * 선점은 행사 줄을 잠그지 않으므로, 지우거나 고칠 재고 줄은 {@code ...ForUpdate}로 잠그고 읽어 그 사이에 선점이 끼어들지 않게 한다.
 */
public interface InventoryRepository {

    /** 그 회차의 재고 — 좌석(id 순)과 수량형 구역(id 순). 잠그지 않는다. 한 문장씩 읽으므로 화면에 보이는 조회에 쓴다. 재고가 없으면 빈 재고다. */
    SessionInventory findBySessionId(long sessionId);

    /** 그 행사 모든 회차의 재고. 잠그지 않는다. 재고가 있는 회차만 담긴다. */
    EventInventory findByEventId(long eventId);

    /** 그 회차의 재고만 담은 행사 재고를 FOR UPDATE로 잠그고 읽는다. */
    EventInventory findSessionForUpdate(long eventId, long sessionId);

    /** 모든 회차에서 그 좌석들의 재고만 담은 행사 재고를 FOR UPDATE로 잠그고 읽는다. 재고가 있는 회차만 담긴다. */
    EventInventory findSeatsForUpdate(long eventId, List<Long> seatIds);

    /** 모든 회차에서 그 수량형 구역의 재고만 담은 행사 재고를 FOR UPDATE로 잠그고 읽는다. 재고가 있는 회차만 담긴다. */
    EventInventory findQuantityZoneForUpdate(long eventId, long zoneId);

    /** 회차가 생겼다 — 그 회차의 재고를 모두 넣는다. */
    void addSession(long eventId, SessionInventory session);

    /** 좌석이 생겼다 — 재고를 넣는다. */
    void addSeats(long eventId, List<SeatStock> seats);

    /** 수량형 구역이 생겼다 — 재고를 넣는다. */
    void addQuantityZones(long eventId, List<QuantityZoneStock> quantityZones);

    /** 수량형 구역의 정원을 지금 값으로 쓴다. 판매 · 선점 · 관계자 확보 · 초대 발권 수는 쓰지 않는다. */
    void updateCapacities(List<QuantityZoneStock> quantityZones);

    /** 좌석 재고의 상태(판매 제외 · 초대 발권)를 지금 값으로 쓴다. 관객의 선점 · 판매는 {@link SeatHoldingPort}가 쓴다. */
    void updateSeats(List<SeatStock> seats);

    /** 수량형 구역의 관계자 확보 수 · 초대 발권 수를 지금 값으로 쓴다. 정원 · 판매 · 선점 수는 쓰지 않는다. */
    void updateStaffShares(List<QuantityZoneStock> quantityZones);

    /** 회차가 지워졌다 — 그 회차의 재고를 모두 지운다. */
    void removeSession(SessionInventory session);

    /** 좌석이 지워졌다 — 재고를 지운다. */
    void removeSeats(List<SeatStock> seats);

    /** 도면을 통째로 바꿨다 — 그 행사의 좌석 재고를 모두 지우고 넘긴 것으로 넣는다. */
    void replaceSeats(long eventId, List<SeatStock> seats);

    /** 수량형 구역이 지워졌다 — 재고를 지운다. */
    void removeQuantityZones(List<QuantityZoneStock> quantityZones);
}
