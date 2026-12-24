package com.ticketon.persistence.eventchange;

import static com.ticketon.persistence.jooq.Tables.EVENT_CHANGE_REQUEST;
import static com.ticketon.persistence.jooq.Tables.EVENT_CHANGE_REQUEST_SEAT;
import static com.ticketon.persistence.jooq.Tables.EVENT_CHANGE_REQUEST_SESSION;

import com.ticketon.application.eventchange.port.out.EventChangeRequestRepository;
import com.ticketon.domain.event.Venue;
import com.ticketon.domain.eventchange.ChangeReason;
import com.ticketon.domain.eventchange.EventChangeRequest;
import com.ticketon.domain.eventchange.EventChangeRequestKind;
import com.ticketon.domain.eventchange.EventChangeRequestStatus;
import com.ticketon.domain.eventchange.NewFloorPlan;
import com.ticketon.domain.eventchange.SessionMove;
import com.ticketon.domain.eventchange.SessionMove.DateAndTime;
import com.ticketon.domain.eventchange.SessionMoves;
import com.ticketon.domain.eventchange.VenueMove;
import com.ticketon.domain.organizer.ExternalLink;
import com.ticketon.domain.organizer.RejectionReason;
import com.ticketon.persistence.jooq.tables.records.EventChangeRequestRecord;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.jooq.DSLContext;
import org.springframework.stereotype.Component;

/** 연기 · 장소 변경 신청의 저장소(event_change_request — V50) 어댑터. */
@Component
public class EventChangeRequestPersistenceAdapter implements EventChangeRequestRepository {

    private final DSLContext dsl;

    public EventChangeRequestPersistenceAdapter(DSLContext dsl) {
        this.dsl = dsl;
    }

    @Override
    public EventChangeRequest add(EventChangeRequest request) {
        if (request.id().isPresent()) {
            throw new IllegalArgumentException("이미 저장된 신청입니다: " + request.id().getAsLong());
        }
        EventChangeRequestRecord row = dsl.newRecord(EVENT_CHANGE_REQUEST);
        row.setEventId(request.eventId());
        row.setKind(request.kind().name());
        row.setStatus(request.status().name());
        row.setReason(request.reason().value());
        request.venueMove().ifPresent(venue -> {
            row.setVenueNameBefore(venue.before().name());
            row.setVenueAddressBefore(venue.before().address());
            row.setVenueNameAfter(venue.after().name());
            row.setVenueAddressAfter(venue.after().address());
            row.setVenueDetailsAfter(venue.venueDetails());
            row.setMapLinkAfter(venue.mapLink() == null ? null : venue.mapLink().value());
        });
        request.newFloorPlan().ifPresent(plan -> row.setNewPlanEventId(plan.draftEventId()));
        row.setRequesterStaffAccountId(request.requesterStaffAccountId());
        row.setRequestedAt(toDatabaseTime(request.requestedAt()));
        row.store();
        request.sessionMoves().values().forEach(move -> addMove(row, move));
        request.newFloorPlan().ifPresent(plan -> dsl.batch(plan.seatOfTicket().entrySet().stream()
                .map(seat -> dsl.insertInto(EVENT_CHANGE_REQUEST_SEAT)
                        .set(EVENT_CHANGE_REQUEST_SEAT.REQUEST_ID, row.getId())
                        .set(EVENT_CHANGE_REQUEST_SEAT.TICKET_ID, seat.getKey())
                        .set(EVENT_CHANGE_REQUEST_SEAT.SEAT_ID, seat.getValue()))
                .toList()).execute());
        return findById(row.getId()).orElseThrow();
    }

    private void addMove(EventChangeRequestRecord request, SessionMove move) {
        dsl.insertInto(EVENT_CHANGE_REQUEST_SESSION)
                .set(EVENT_CHANGE_REQUEST_SESSION.REQUEST_ID, request.getId())
                .set(EVENT_CHANGE_REQUEST_SESSION.SESSION_ID, move.sessionId())
                .set(EVENT_CHANGE_REQUEST_SESSION.EVENT_ID, request.getEventId())
                .set(EVENT_CHANGE_REQUEST_SESSION.DATE_BEFORE, move.before().date())
                .set(EVENT_CHANGE_REQUEST_SESSION.START_TIME_BEFORE, move.before().startTime())
                .set(EVENT_CHANGE_REQUEST_SESSION.END_TIME_BEFORE, move.before().endTime())
                .set(EVENT_CHANGE_REQUEST_SESSION.DATE_AFTER, move.after().date())
                .set(EVENT_CHANGE_REQUEST_SESSION.START_TIME_AFTER, move.after().startTime())
                .set(EVENT_CHANGE_REQUEST_SESSION.END_TIME_AFTER, move.after().endTime())
                .execute();
    }

    @Override
    public Optional<EventChangeRequest> findById(long requestId) {
        return dsl.selectFrom(EVENT_CHANGE_REQUEST).where(EVENT_CHANGE_REQUEST.ID.eq(requestId)).fetchOptional().map(this::toRequest);
    }

    @Override
    public Optional<EventChangeRequest> findByIdForUpdate(long requestId) {
        return dsl.selectFrom(EVENT_CHANGE_REQUEST).where(EVENT_CHANGE_REQUEST.ID.eq(requestId)).forUpdate().fetchOptional().map(this::toRequest);
    }

    @Override
    public List<EventChangeRequest> findPending(long eventId) {
        return dsl.selectFrom(EVENT_CHANGE_REQUEST).where(EVENT_CHANGE_REQUEST.EVENT_ID.eq(eventId))
                .and(EVENT_CHANGE_REQUEST.STATUS.eq(EventChangeRequestStatus.REQUESTED.name())).orderBy(EVENT_CHANGE_REQUEST.ID)
                .fetch().map(this::toRequest);
    }

    @Override
    public void updateStatus(EventChangeRequest closed) {
        dsl.update(EVENT_CHANGE_REQUEST)
                .set(EVENT_CHANGE_REQUEST.STATUS, closed.status().name())
                .set(EVENT_CHANGE_REQUEST.CLOSED_AT, toDatabaseTime(closed.closedAt().orElseThrow()))
                .set(EVENT_CHANGE_REQUEST.REJECTION_REASON, closed.rejectionReason().map(RejectionReason::text).orElse(null))
                .where(EVENT_CHANGE_REQUEST.ID.eq(closed.id().orElseThrow()))
                .execute();
    }

    private EventChangeRequest toRequest(EventChangeRequestRecord row) {
        return EventChangeRequest.restore(row.getId(), row.getEventId(), venueMoveOf(row), movesOf(row.getId()), newFloorPlanOf(row),
                new ChangeReason(row.getReason()),
                row.getRequesterStaffAccountId(), row.getRequestedAt().toInstant(), EventChangeRequestStatus.valueOf(row.getStatus()),
                row.getClosedAt() == null ? null : row.getClosedAt().toInstant(),
                row.getRejectionReason() == null ? null : RejectionReason.of(row.getRejectionReason()));
    }

    private static VenueMove venueMoveOf(EventChangeRequestRecord row) {
        return EventChangeRequestKind.valueOf(row.getKind()) == EventChangeRequestKind.POSTPONEMENT ? null
                : new VenueMove(new Venue(row.getVenueNameBefore(), row.getVenueAddressBefore()),
                        new Venue(row.getVenueNameAfter(), row.getVenueAddressAfter()), row.getVenueDetailsAfter(),
                        row.getMapLinkAfter() == null ? null : ExternalLink.of(row.getMapLinkAfter()));
    }

    private NewFloorPlan newFloorPlanOf(EventChangeRequestRecord row) {
        return row.getNewPlanEventId() == null ? null : new NewFloorPlan(row.getNewPlanEventId(),
                dsl.selectFrom(EVENT_CHANGE_REQUEST_SEAT).where(EVENT_CHANGE_REQUEST_SEAT.REQUEST_ID.eq(row.getId()))
                        .fetchMap(EVENT_CHANGE_REQUEST_SEAT.TICKET_ID, EVENT_CHANGE_REQUEST_SEAT.SEAT_ID));
    }

    private SessionMoves movesOf(long requestId) {
        return new SessionMoves(dsl.selectFrom(EVENT_CHANGE_REQUEST_SESSION).where(EVENT_CHANGE_REQUEST_SESSION.REQUEST_ID.eq(requestId))
                .fetch(row -> new SessionMove(row.getSessionId(),
                        new DateAndTime(row.getDateBefore(), row.getStartTimeBefore(), row.getEndTimeBefore()),
                        new DateAndTime(row.getDateAfter(), row.getStartTimeAfter(), row.getEndTimeAfter()))));
    }

    private static OffsetDateTime toDatabaseTime(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }
}
