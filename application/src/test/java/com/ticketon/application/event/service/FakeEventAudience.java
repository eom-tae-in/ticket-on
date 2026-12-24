package com.ticketon.application.event.service;

import com.ticketon.application.event.port.out.EventAudiencePort;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** 메모리의 예매자 — 어느 행사든 넣어 둔 예매자와 팔린 블록을 답한다. */
final class FakeEventAudience implements EventAudiencePort {

    List<Long> audience = List.of();
    final Set<Long> soldBlocks = new HashSet<>();

    @Override
    public List<Long> findAudienceWithTickets(long eventId) {
        return audience;
    }

    @Override
    public boolean hasSoldSeat(long eventId, long blockId) {
        return soldBlocks.contains(blockId);
    }
}
