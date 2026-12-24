package com.ticketon.application.eventchange.port.in;

import com.ticketon.domain.eventchange.EventChangeRequest;
import com.ticketon.domain.eventchange.EventChangeRequestKind;
import com.ticketon.domain.eventchange.SessionMove;
import com.ticketon.domain.eventchange.VenueMove;
import java.time.Instant;
import java.util.List;

/**
 * 승인을 기다리는 신청.
 *
 * @param venueMove    연기면 null
 * @param sessionMoves 옮기는 회차 — 이른 순. 장소만 바꾸면 비어 있다
 * @param newFloorPlan 좌석 배치도 함께 바꾸는지
 */
public record PendingEventChangeResult(long requestId, EventChangeRequestKind kind, VenueMove venueMove, List<SessionMove> sessionMoves,
        boolean newFloorPlan, String reason, Instant requestedAt) {

    public static PendingEventChangeResult from(EventChangeRequest request) {
        return new PendingEventChangeResult(request.id().orElseThrow(), request.kind(), request.venueMove().orElse(null),
                request.sessionMoves().values(), request.newFloorPlan().isPresent(), request.reason().value(), request.requestedAt());
    }
}
