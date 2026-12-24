package com.ticketon.application.event.port.out;

import com.ticketon.domain.event.PerformerChange;
import java.util.List;

/** 주최자가 알린 출연자 변경 저장소(docs/04 "출연자 변경"). 고치거나 지우지 않는다 — 이미 산 관객의 권리가 여기서 나온다. */
public interface PerformerChangeRepository {

    /** @param eventId 바뀐 회차의 행사 */
    void add(long eventId, PerformerChange change);

    /** 그 행사에서 알린 변경 전부 — 알린 순서대로. */
    List<PerformerChange> findByEvent(long eventId);
}
