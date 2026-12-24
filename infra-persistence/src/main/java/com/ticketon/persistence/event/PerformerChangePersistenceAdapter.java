package com.ticketon.persistence.event;

import static com.ticketon.persistence.jooq.Tables.PERFORMER_CHANGE;

import com.ticketon.application.event.port.out.PerformerChangeRepository;
import com.ticketon.domain.event.PerformerChange;
import java.time.ZoneOffset;
import java.util.List;
import org.jooq.DSLContext;
import org.springframework.stereotype.Component;

/** 출연자 변경 저장소(performer_change — V47) 어댑터. */
@Component
public class PerformerChangePersistenceAdapter implements PerformerChangeRepository {

    private final DSLContext dsl;

    public PerformerChangePersistenceAdapter(DSLContext dsl) {
        this.dsl = dsl;
    }

    @Override
    public void add(long eventId, PerformerChange change) {
        dsl.insertInto(PERFORMER_CHANGE)
                .set(PERFORMER_CHANGE.EVENT_ID, eventId)
                .set(PERFORMER_CHANGE.SESSION_ID, change.sessionId())
                .set(PERFORMER_CHANGE.DESCRIPTION, change.description())
                .set(PERFORMER_CHANGE.ANNOUNCED_AT, change.announcedAt().atOffset(ZoneOffset.UTC))
                .execute();
    }

    @Override
    public List<PerformerChange> findByEvent(long eventId) {
        return dsl.selectFrom(PERFORMER_CHANGE)
                .where(PERFORMER_CHANGE.EVENT_ID.eq(eventId))
                .orderBy(PERFORMER_CHANGE.ANNOUNCED_AT, PERFORMER_CHANGE.ID)
                .fetch(row -> new PerformerChange(row.getSessionId(), row.getDescription(), row.getAnnouncedAt().toInstant()));
    }
}
