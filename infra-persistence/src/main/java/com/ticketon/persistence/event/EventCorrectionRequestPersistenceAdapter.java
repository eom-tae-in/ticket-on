package com.ticketon.persistence.event;

import static com.ticketon.persistence.jooq.Tables.EVENT_CORRECTION_REQUEST;

import com.ticketon.application.event.port.out.EventCorrectionRequestRepository;
import com.ticketon.domain.event.EventChangeHistoryTarget;
import com.ticketon.domain.event.EventCorrectionRequest;
import com.ticketon.domain.event.EventCorrectionStatus;
import com.ticketon.persistence.jooq.tables.records.EventCorrectionRequestRecord;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.jooq.DSLContext;
import org.springframework.stereotype.Component;

/** 수정 요청 저장소(event_correction_request — V52) 어댑터. */
@Component
public class EventCorrectionRequestPersistenceAdapter implements EventCorrectionRequestRepository {

    private final DSLContext dsl;

    public EventCorrectionRequestPersistenceAdapter(DSLContext dsl) {
        this.dsl = dsl;
    }

    @Override
    public EventCorrectionRequest add(EventCorrectionRequest newRequest) {
        if (newRequest.id().isPresent()) {
            throw new IllegalArgumentException("이미 저장된 수정 요청입니다: " + newRequest.id().getAsLong());
        }
        return toRequest(dsl.insertInto(EVENT_CORRECTION_REQUEST)
                .set(EVENT_CORRECTION_REQUEST.EVENT_ID, newRequest.eventId())
                .set(EVENT_CORRECTION_REQUEST.TARGET, newRequest.target().name())
                .set(EVENT_CORRECTION_REQUEST.CONTENT, newRequest.content())
                .set(EVENT_CORRECTION_REQUEST.DUE_DATE, newRequest.dueDate())
                .set(EVENT_CORRECTION_REQUEST.REQUESTED_AT, toDatabaseTime(newRequest.requestedAt()))
                .set(EVENT_CORRECTION_REQUEST.STATUS, newRequest.status().name())
                .returning()
                .fetchSingle());
    }

    @Override
    public Optional<EventCorrectionRequest> findById(long requestId) {
        return dsl.selectFrom(EVENT_CORRECTION_REQUEST).where(EVENT_CORRECTION_REQUEST.ID.eq(requestId)).fetchOptional()
                .map(EventCorrectionRequestPersistenceAdapter::toRequest);
    }

    @Override
    public Optional<EventCorrectionRequest> findByIdForUpdate(long requestId) {
        return dsl.selectFrom(EVENT_CORRECTION_REQUEST).where(EVENT_CORRECTION_REQUEST.ID.eq(requestId)).forUpdate().fetchOptional()
                .map(EventCorrectionRequestPersistenceAdapter::toRequest);
    }

    @Override
    public List<EventCorrectionRequest> findOpen(long eventId) {
        return dsl.selectFrom(EVENT_CORRECTION_REQUEST)
                .where(EVENT_CORRECTION_REQUEST.EVENT_ID.eq(eventId))
                .and(EVENT_CORRECTION_REQUEST.CLOSED_AT.isNull())
                .orderBy(EVENT_CORRECTION_REQUEST.ID)
                .fetch(EventCorrectionRequestPersistenceAdapter::toRequest);
    }

    @Override
    public void update(EventCorrectionRequest changed) {
        long requestId = changed.id().orElseThrow();
        int updated = dsl.update(EVENT_CORRECTION_REQUEST)
                .set(EVENT_CORRECTION_REQUEST.STATUS, changed.status().name())
                .set(EVENT_CORRECTION_REQUEST.FIXED_AT, changed.fixedAt().map(EventCorrectionRequestPersistenceAdapter::toDatabaseTime).orElse(null))
                .set(EVENT_CORRECTION_REQUEST.CLOSED_AT,
                        changed.closedAt().map(EventCorrectionRequestPersistenceAdapter::toDatabaseTime).orElse(null))
                .where(EVENT_CORRECTION_REQUEST.ID.eq(requestId))
                .execute();
        if (updated == 0) {
            throw new IllegalArgumentException("표에 없는 수정 요청입니다: " + requestId);
        }
    }

    private static EventCorrectionRequest toRequest(EventCorrectionRequestRecord row) {
        return EventCorrectionRequest.restore(row.getId(), row.getEventId(), EventChangeHistoryTarget.valueOf(row.getTarget()), row.getContent(),
                row.getDueDate(), row.getRequestedAt().toInstant(), EventCorrectionStatus.valueOf(row.getStatus()), toInstant(row.getFixedAt()),
                toInstant(row.getClosedAt()));
    }

    private static OffsetDateTime toDatabaseTime(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }

    private static Instant toInstant(OffsetDateTime time) {
        return time == null ? null : time.toInstant();
    }
}
