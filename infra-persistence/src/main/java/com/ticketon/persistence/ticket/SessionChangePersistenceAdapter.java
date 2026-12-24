package com.ticketon.persistence.ticket;

import static com.ticketon.persistence.jooq.Tables.SESSION_CHANGE;

import com.ticketon.application.ticket.port.out.SessionChangeRepository;
import com.ticketon.domain.ticket.DeductionExemptionCause;
import com.ticketon.domain.ticket.SessionChange;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.EnumSet;
import java.util.Set;
import org.jooq.DSLContext;
import org.springframework.stereotype.Component;

/** 회차 변경 저장소(session_change — V49) 어댑터. */
@Component
public class SessionChangePersistenceAdapter implements SessionChangeRepository {

    private final DSLContext dsl;

    public SessionChangePersistenceAdapter(DSLContext dsl) {
        this.dsl = dsl;
    }

    @Override
    public void addAll(long eventId, Collection<SessionChange> changes) {
        for (SessionChange change : changes) {
            dsl.insertInto(SESSION_CHANGE)
                    .set(SESSION_CHANGE.EVENT_ID, eventId)
                    .set(SESSION_CHANGE.SESSION_ID, change.sessionId())
                    .set(SESSION_CHANGE.CAUSE, change.cause().name())
                    .set(SESSION_CHANGE.CHANGED_AT, change.changedAt().atOffset(ZoneOffset.UTC))
                    .execute();
        }
    }

    @Override
    public Set<DeductionExemptionCause> causesSince(Collection<Long> sessionIds, Instant since) {
        Set<DeductionExemptionCause> causes = EnumSet.noneOf(DeductionExemptionCause.class);
        dsl.selectDistinct(SESSION_CHANGE.CAUSE).from(SESSION_CHANGE)
                .where(SESSION_CHANGE.SESSION_ID.in(sessionIds))
                .and(SESSION_CHANGE.CHANGED_AT.gt(since.atOffset(ZoneOffset.UTC)))
                .fetch(SESSION_CHANGE.CAUSE)
                .forEach(cause -> causes.add(DeductionExemptionCause.valueOf(cause)));
        return causes;
    }
}
