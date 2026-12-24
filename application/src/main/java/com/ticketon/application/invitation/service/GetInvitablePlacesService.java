package com.ticketon.application.invitation.service;

import com.ticketon.application.invitation.port.in.GetInvitablePlacesQuery;
import com.ticketon.application.invitation.port.in.GetInvitablePlacesUseCase;
import com.ticketon.application.invitation.port.in.InvitablePlacesResult;
import com.ticketon.application.invitation.port.in.InvitablePlacesResult.InvitableZone;
import com.ticketon.domain.invitation.InvitationPeriod;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.OptionalLong;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/** 초대에 쓸 수 있는 자리 보기 — 일정 · 도면 · 재고를 스냅숏 하나로 읽는다. */
@Service
public class GetInvitablePlacesService implements GetInvitablePlacesUseCase {

    private final InvitationEditing editing;
    private final InvitableStock invitableStock;
    private final Clock clock;

    GetInvitablePlacesService(InvitationEditing editing, InvitableStock invitableStock, Clock clock) {
        this.editing = editing;
        this.invitableStock = invitableStock;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public InvitablePlacesResult get(GetInvitablePlacesQuery query) {
        InvitationEvent target = editing.readFor(query.actingStaff(), query.eventId());
        Instant now = clock.instant();
        List<Long> sessionIds = InvitationPeriod.requireOpenSessions(target.schedule(), query.sessionIds(), now);
        List<Long> seatIds = sessionIds.size() > 1 ? List.of()
                : invitableStock.seatIds(target, sessionIds.getFirst(), OptionalLong.empty(), now).stream().sorted().toList();
        return new InvitablePlacesResult(seatIds, invitableStock.headcounts(target, sessionIds, now).entrySet().stream()
                .map(zone -> new InvitableZone(zone.getKey(), zone.getValue()))
                .toList());
    }
}
