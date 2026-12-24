package com.ticketon.application.event.service;

import com.ticketon.application.event.port.out.FloorPlanRepository;
import com.ticketon.domain.event.FloorPlan;
import java.time.Instant;

/** 도면을 다른 행사로 복사해 저장한다. 좌석은 구역을 id로 가리키므로 구역을 먼저 저장해 id를 받은 뒤 블록과 좌석을 얹는다. */
public final class FloorPlanCopy {

    private FloorPlanCopy() {
    }

    public static void save(FloorPlanRepository repository, FloorPlan original, long copyId, Instant now) {
        FloorPlan copied = repository.save(original.copyZonesFor(copyId), now);
        copied.copyBlocksFrom(original);
        repository.save(copied, now);
    }
}
