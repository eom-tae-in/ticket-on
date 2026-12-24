package com.ticketon.persistence.settlement;

import static com.ticketon.persistence.jooq.Tables.EVENT;
import static com.ticketon.persistence.jooq.Tables.ORGANIZER_RECEIVABLE;
import static org.jooq.impl.DSL.sum;

import com.ticketon.application.settlement.port.out.OrganizerClosingQueryPort;
import com.ticketon.application.settlement.query.UnsettledEvent;
import com.ticketon.domain.event.EventStatus;
import com.ticketon.domain.pricing.Money;
import com.ticketon.domain.settlement.ReceivableStatus;
import java.math.BigDecimal;
import java.util.List;
import org.jooq.DSLContext;
import org.springframework.stereotype.Component;

/** {@link OrganizerClosingQueryPort}의 jOOQ 구현. */
@Component
public class OrganizerClosingQueryPersistenceAdapter implements OrganizerClosingQueryPort {

    private final DSLContext dsl;

    public OrganizerClosingQueryPersistenceAdapter(DSLContext dsl) {
        this.dsl = dsl;
    }

    @Override
    public List<UnsettledEvent> unsettledEventsOf(long organizerId) {
        return dsl.select(EVENT.ID, EVENT.TITLE, EVENT.STATUS)
                .from(EVENT)
                .where(EVENT.ORGANIZER_ID.eq(organizerId))
                .and(EVENT.STATUS.notIn(EventStatus.DRAFT.name(), EventStatus.SETTLED.name()))
                .and(EVENT.DELETED_AT.isNull())
                .and(EVENT.PLAN_DRAFT_OF.isNull())
                .orderBy(EVENT.ID)
                .fetch(row -> new UnsettledEvent(row.value1(), row.value2(), EventStatus.valueOf(row.value3())));
    }

    @Override
    public Money openReceivableOf(long organizerId) {
        BigDecimal total = dsl.select(sum(ORGANIZER_RECEIVABLE.AMOUNT))
                .from(ORGANIZER_RECEIVABLE)
                .where(ORGANIZER_RECEIVABLE.ORGANIZER_ID.eq(organizerId))
                .and(ORGANIZER_RECEIVABLE.STATUS.eq(ReceivableStatus.OPEN.name()))
                .fetchSingle()
                .value1();
        return total == null ? Money.ZERO : Money.of(total.longValueExact());
    }
}
