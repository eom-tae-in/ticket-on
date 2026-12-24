package com.ticketon.application.inventory.service;

import com.ticketon.application.event.port.out.FloorPlanRepository;
import com.ticketon.application.inventory.port.in.ChangeStaffReservationCommand;
import com.ticketon.application.inventory.port.in.ChangeStaffReservationUseCase;
import com.ticketon.application.inventory.port.in.StaffSeatsResult;
import com.ticketon.application.inventory.port.out.InventoryRepository;
import com.ticketon.application.inventory.service.StaffSeatEditing.Locked;
import com.ticketon.domain.inventory.EventInventory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 수량형 구역의 관계자 확보 수 정하기 — 발권한 초대권 수 하한과 남은 자리 상한은 {@link EventInventory#changeStaffReservation}이 갖고, 여기서는 줄을
 * 잠그고 읽어 저장하고 조작 기록을 남긴다. 바뀐 것이 없으면 저장도 기록도 하지 않는다.
 */
@Service
public class ChangeStaffReservationService implements ChangeStaffReservationUseCase {

    private final StaffSeatEditing editing;
    private final StaffSeatsReader reader;
    private final InventoryRepository inventoryRepository;
    private final FloorPlanRepository floorPlanRepository;

    public ChangeStaffReservationService(StaffSeatEditing editing, StaffSeatsReader reader, InventoryRepository inventoryRepository,
            FloorPlanRepository floorPlanRepository) {
        this.editing = editing;
        this.reader = reader;
        this.inventoryRepository = inventoryRepository;
        this.floorPlanRepository = floorPlanRepository;
    }

    @Override
    @Transactional
    public StaffSeatsResult change(ChangeStaffReservationCommand command) {
        Locked locked = editing.lock(command.actingStaff(), command.eventId(), command.sessionIds());
        String zoneName = floorPlanRepository.findByEventId(command.eventId()).zone(command.zoneId()).name().value();
        EventInventory inventory = inventoryRepository.findQuantityZoneForUpdate(command.eventId(), command.zoneId());

        if (inventory.changeStaffReservation(command.zoneId(), command.count(), locked.sessionIds())) {
            inventoryRepository.updateStaffShares(locked.sessionIds().stream()
                    .map(sessionId -> inventory.session(sessionId).quantityZone(command.zoneId()))
                    .toList());
            editing.record(locked, "관계자 확보 · " + zoneName + " " + command.count() + "석");
        }
        return reader.read(locked.schedule(), locked.now());
    }
}
