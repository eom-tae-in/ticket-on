package com.ticketon.application.settlement.port.out;

import com.ticketon.domain.settlement.Settlement;
import java.util.Optional;

/** 마친 정산의 저장소. */
public interface SettlementRepository {

    Optional<Settlement> findByEventId(long eventId);

    void add(Settlement settlement);
}
