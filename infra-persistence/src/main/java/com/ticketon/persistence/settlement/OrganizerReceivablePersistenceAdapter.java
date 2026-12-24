package com.ticketon.persistence.settlement;

import static com.ticketon.persistence.jooq.Tables.ORGANIZER_RECEIVABLE;

import com.ticketon.application.settlement.port.out.OrganizerReceivableRepository;
import com.ticketon.domain.pricing.Money;
import com.ticketon.domain.settlement.OrganizerReceivable;
import com.ticketon.domain.settlement.ReceivableStatus;
import com.ticketon.persistence.jooq.tables.records.OrganizerReceivableRecord;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.jooq.DSLContext;
import org.springframework.stereotype.Component;

/** 주최자 미수금 저장 어댑터(organizer_receivable — V52). */
@Component
public class OrganizerReceivablePersistenceAdapter implements OrganizerReceivableRepository {

    private final DSLContext dsl;

    public OrganizerReceivablePersistenceAdapter(DSLContext dsl) {
        this.dsl = dsl;
    }

    @Override
    public Optional<OrganizerReceivable> findById(long receivableId) {
        return dsl.selectFrom(ORGANIZER_RECEIVABLE).where(ORGANIZER_RECEIVABLE.ID.eq(receivableId)).fetchOptional()
                .map(OrganizerReceivablePersistenceAdapter::toReceivable);
    }

    @Override
    public List<OrganizerReceivable> findOpenByOrganizerId(long organizerId) {
        return dsl.selectFrom(ORGANIZER_RECEIVABLE)
                .where(ORGANIZER_RECEIVABLE.ORGANIZER_ID.eq(organizerId))
                .and(ORGANIZER_RECEIVABLE.STATUS.eq(ReceivableStatus.OPEN.name()))
                .orderBy(ORGANIZER_RECEIVABLE.ID)
                .fetch(OrganizerReceivablePersistenceAdapter::toReceivable);
    }

    @Override
    public void add(OrganizerReceivable receivable) {
        dsl.insertInto(ORGANIZER_RECEIVABLE)
                .set(ORGANIZER_RECEIVABLE.ORGANIZER_ID, receivable.organizerId())
                .set(ORGANIZER_RECEIVABLE.EVENT_ID, receivable.eventId())
                .set(ORGANIZER_RECEIVABLE.AMOUNT, receivable.amount().won())
                .set(ORGANIZER_RECEIVABLE.ARISEN_AT, receivable.arisenAt().atOffset(ZoneOffset.UTC))
                .set(ORGANIZER_RECEIVABLE.STATUS, receivable.status().name())
                .execute();
    }

    @Override
    public void saveClosed(OrganizerReceivable receivable) {
        dsl.update(ORGANIZER_RECEIVABLE)
                .set(ORGANIZER_RECEIVABLE.STATUS, receivable.status().name())
                .set(ORGANIZER_RECEIVABLE.CLOSED_AT, receivable.closedAt().orElseThrow().atOffset(ZoneOffset.UTC))
                .set(ORGANIZER_RECEIVABLE.DEDUCTED_EVENT_ID,
                        receivable.deductedEventId().isPresent() ? receivable.deductedEventId().getAsLong() : null)
                .set(ORGANIZER_RECEIVABLE.PAID_ON, receivable.paidOn().orElse(null))
                .where(ORGANIZER_RECEIVABLE.ID.eq(receivable.id().orElseThrow()))
                .execute();
    }

    private static OrganizerReceivable toReceivable(OrganizerReceivableRecord row) {
        return OrganizerReceivable.restore(row.getId(), row.getOrganizerId(), row.getEventId(), Money.of(row.getAmount()),
                row.getArisenAt().toInstant(), ReceivableStatus.valueOf(row.getStatus()),
                row.getClosedAt() == null ? null : row.getClosedAt().toInstant(), row.getDeductedEventId(), row.getPaidOn());
    }
}
