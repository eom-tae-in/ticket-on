package com.ticketon.persistence.event;

import static com.ticketon.persistence.jooq.Tables.EVENT_PAGE_TAKEDOWN;

import com.ticketon.application.event.port.out.EventPageTakedownRepository;
import com.ticketon.domain.event.EventPageTakedown;
import java.time.ZoneOffset;
import java.util.Optional;
import org.jooq.DSLContext;
import org.springframework.stereotype.Component;

/** 행사 페이지 내리기 저장소(event_page_takedown — V54) 어댑터. */
@Component
public class EventPageTakedownPersistenceAdapter implements EventPageTakedownRepository {

    private final DSLContext dsl;

    public EventPageTakedownPersistenceAdapter(DSLContext dsl) {
        this.dsl = dsl;
    }

    @Override
    public void add(EventPageTakedown newTakedown) {
        dsl.insertInto(EVENT_PAGE_TAKEDOWN)
                .set(EVENT_PAGE_TAKEDOWN.EVENT_ID, newTakedown.eventId())
                .set(EVENT_PAGE_TAKEDOWN.REASON, newTakedown.reason())
                .set(EVENT_PAGE_TAKEDOWN.TAKEN_DOWN_AT, newTakedown.takenDownAt().atOffset(ZoneOffset.UTC))
                .execute();
    }

    @Override
    public Optional<EventPageTakedown> findActive(long eventId) {
        return dsl.selectFrom(EVENT_PAGE_TAKEDOWN)
                .where(EVENT_PAGE_TAKEDOWN.EVENT_ID.eq(eventId))
                .and(EVENT_PAGE_TAKEDOWN.RESTORED_AT.isNull())
                .fetchOptional(row -> EventPageTakedown.restore(row.getId(), eventId, row.getReason(), row.getTakenDownAt().toInstant(), null));
    }

    @Override
    public void update(EventPageTakedown restored) {
        dsl.update(EVENT_PAGE_TAKEDOWN)
                .set(EVENT_PAGE_TAKEDOWN.RESTORED_AT, restored.restoredAt().map(at -> at.atOffset(ZoneOffset.UTC)).orElse(null))
                .where(EVENT_PAGE_TAKEDOWN.ID.eq(restored.id().orElseThrow()))
                .execute();
    }
}
