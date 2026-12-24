package com.ticketon.persistence.eventchange;

import static com.ticketon.persistence.jooq.Tables.EVENT;
import static com.ticketon.persistence.jooq.Tables.EVENT_CHANGE_REQUEST;
import static com.ticketon.persistence.jooq.Tables.SEAT_REASSIGNMENT;

import com.ticketon.application.eventchange.port.out.FloorPlanDraftRepository;
import com.ticketon.domain.eventchange.EventChangeRequestStatus;
import com.ticketon.domain.eventchange.SeatReassignment;
import java.util.List;
import java.util.OptionalLong;
import org.jooq.DSLContext;
import org.jooq.impl.DSL;
import org.springframework.stereotype.Component;

/** 새 도면의 초안(event.plan_draft_of — V51)과 재배정표(seat_reassignment — V51) 어댑터. */
@Component
public class FloorPlanDraftPersistenceAdapter implements FloorPlanDraftRepository {

    private final DSLContext dsl;

    public FloorPlanDraftPersistenceAdapter(DSLContext dsl) {
        this.dsl = dsl;
    }

    @Override
    public OptionalLong findOpenDraft(long eventId) {
        Long draftEventId = dsl.select(DSL.max(EVENT.ID)).from(EVENT)
                .where(EVENT.PLAN_DRAFT_OF.eq(eventId))
                .andNotExists(DSL.selectOne().from(EVENT_CHANGE_REQUEST)
                        .where(EVENT_CHANGE_REQUEST.NEW_PLAN_EVENT_ID.eq(EVENT.ID))
                        .and(EVENT_CHANGE_REQUEST.STATUS.in(EventChangeRequestStatus.REQUESTED.name(), EventChangeRequestStatus.APPROVED.name())))
                .fetchSingle().value1();
        return draftEventId == null ? OptionalLong.empty() : OptionalLong.of(draftEventId);
    }

    @Override
    public void markDraft(long draftEventId, long eventId) {
        dsl.update(EVENT).set(EVENT.PLAN_DRAFT_OF, eventId).where(EVENT.ID.eq(draftEventId)).execute();
    }

    @Override
    public void addReassignments(long eventId, long requestId, List<SeatReassignment> reassignments) {
        dsl.batch(reassignments.stream()
                .map(moved -> dsl.insertInto(SEAT_REASSIGNMENT)
                        .set(SEAT_REASSIGNMENT.REQUEST_ID, requestId)
                        .set(SEAT_REASSIGNMENT.TICKET_ID, moved.ticketId())
                        .set(SEAT_REASSIGNMENT.EVENT_ID, eventId)
                        .set(SEAT_REASSIGNMENT.OLD_SEAT_ID, moved.oldSeatId())
                        .set(SEAT_REASSIGNMENT.NEW_SEAT_ID, moved.newSeatId()))
                .toList()).execute();
    }

    @Override
    public List<SeatReassignment> findReassignments(long requestId) {
        return dsl.selectFrom(SEAT_REASSIGNMENT).where(SEAT_REASSIGNMENT.REQUEST_ID.eq(requestId)).orderBy(SEAT_REASSIGNMENT.OLD_SEAT_ID)
                .fetch(row -> new SeatReassignment(row.getTicketId(), row.getOldSeatId(), row.getNewSeatId()));
    }
}
