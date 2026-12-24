package com.ticketon.application.invitation.service;

import com.ticketon.application.invitation.port.in.RecommendInvitationSeatsQuery;
import com.ticketon.application.invitation.port.in.RecommendInvitationSeatsUseCase;
import com.ticketon.domain.invitation.AdjacentSeats;
import com.ticketon.domain.invitation.InvitationPeriod;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/** 연석 추천 — 그 회차에 지금 초대할 수 있는 좌석에서만 찾는다. 추천한 좌석을 잡아 두지는 않는다. */
@Service
public class RecommendInvitationSeatsService implements RecommendInvitationSeatsUseCase {

    private final InvitationEditing editing;
    private final InvitableStock invitableStock;
    private final Clock clock;

    RecommendInvitationSeatsService(InvitationEditing editing, InvitableStock invitableStock, Clock clock) {
        this.editing = editing;
        this.invitableStock = invitableStock;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Optional<AdjacentSeats> recommend(RecommendInvitationSeatsQuery query) {
        InvitationEvent target = editing.readFor(query.actingStaff(), query.eventId());
        Instant now = clock.instant();
        InvitationPeriod.requireOpenSessions(target.schedule(), Set.of(query.sessionId()), now);
        return AdjacentSeats.recommend(target.floorPlan(), invitableStock.seatIds(target, query.sessionId(), query.zoneId(), now), query.count());
    }
}
