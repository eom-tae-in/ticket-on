package com.ticketon.application.inventory.service;

import com.ticketon.application.inventory.port.in.ChangeSeatExclusionCommand;
import com.ticketon.application.inventory.port.in.ChangeSeatExclusionUseCase;
import com.ticketon.application.inventory.port.in.StaffSeatsResult;
import com.ticketon.application.inventory.port.out.InventoryRepository;
import com.ticketon.application.inventory.service.StaffSeatEditing.Locked;
import com.ticketon.domain.inventory.EventInventory;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 판매 제외 좌석 정하기 · 풀기 — 팔린 좌석 · 초대권이 걸린 좌석을 막는 규칙은 {@link EventInventory}가 갖고, 여기서는 줄을 잠그고 읽어 고른 좌석 ·
 * 회차마다 적용한 뒤 저장하고 조작 기록을 남긴다. 고른 좌석 중 하나라도 막히면 트랜잭션이 되돌려져 아무것도 바뀌지 않는다. 바뀐 것이 없으면 저장도
 * 기록도 하지 않는다.
 */
@Service
public class ChangeSeatExclusionService implements ChangeSeatExclusionUseCase {

    private final StaffSeatEditing editing;
    private final StaffSeatsReader reader;
    private final InventoryRepository inventoryRepository;

    public ChangeSeatExclusionService(StaffSeatEditing editing, StaffSeatsReader reader, InventoryRepository inventoryRepository) {
        this.editing = editing;
        this.reader = reader;
        this.inventoryRepository = inventoryRepository;
    }

    @Override
    @Transactional
    public StaffSeatsResult change(ChangeSeatExclusionCommand command) {
        Locked locked = editing.lock(command.actingStaff(), command.eventId(), command.sessionIds());
        List<Long> seatIds = command.seatIds().stream().sorted().toList();
        EventInventory inventory = inventoryRepository.findSeatsForUpdate(command.eventId(), seatIds);

        int changedSeats = 0;
        for (long seatId : seatIds) {
            boolean changed = command.excluded() ? inventory.excludeSeat(seatId, locked.sessionIds())
                    : inventory.includeSeat(seatId, locked.sessionIds());
            changedSeats += changed ? 1 : 0;
        }
        if (changedSeats > 0) {
            inventoryRepository.updateSeats(locked.sessionIds().stream()
                    .flatMap(sessionId -> inventory.session(sessionId).seats().stream())
                    .toList());
            editing.record(locked, (command.excluded() ? "판매 제외 · " : "판매 제외 해제 · ") + changedSeats + "석");
        }
        return reader.read(locked.schedule(), locked.now());
    }
}
