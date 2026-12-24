package com.ticketon.persistence.admin;

import static com.ticketon.persistence.jooq.Tables.EVENT_SALES_PAUSE;
import static com.ticketon.persistence.jooq.tables.Event.EVENT;

import com.ticketon.application.admin.port.out.OrganizerEventQueryPort;
import com.ticketon.application.admin.query.OrganizerEventToSuspend;
import com.ticketon.domain.event.EventStatus;
import com.ticketon.domain.event.SalesPauseCause;
import java.util.List;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.impl.DSL;
import org.springframework.stereotype.Component;

/** 정지 화면이 읽는 주최자의 행사({@link OrganizerEventQueryPort}). */
@Component
class OrganizerEventQueryPersistenceAdapter implements OrganizerEventQueryPort {

    private static final List<String> SUSPENDABLE = List.of(EventStatus.AWAITING_OPEN.name(), EventStatus.ON_SALE.name(),
            EventStatus.SALES_PAUSED.name(), EventStatus.SALES_CLOSED.name(), EventStatus.ENDED.name());

    private final DSLContext dsl;

    OrganizerEventQueryPersistenceAdapter(DSLContext dsl) {
        this.dsl = dsl;
    }

    @Override
    public List<OrganizerEventToSuspend> findToSuspend(long organizerId) {
        Field<Boolean> held = DSL.field(heldBySuspension());
        return dsl.select(EVENT.ID, EVENT.TITLE, EVENT.STATUS, held)
                .from(EVENT)
                .where(EVENT.ORGANIZER_ID.eq(organizerId))
                .and(EVENT.STATUS.in(SUSPENDABLE))
                .and(EVENT.DELETED_AT.isNull())
                .orderBy(EVENT.STATUS.eq(EventStatus.ENDED.name()), EVENT.ID.desc())
                .fetch(row -> new OrganizerEventToSuspend(row.value1(), row.value2(), EventStatus.valueOf(row.value3()), row.value4()));
    }

    @Override
    public List<Long> findHeldBySuspension(long organizerId) {
        return dsl.select(EVENT.ID)
                .from(EVENT)
                .where(EVENT.ORGANIZER_ID.eq(organizerId))
                .and(heldBySuspension())
                .orderBy(EVENT.ID)
                .fetch(EVENT.ID);
    }

    private static Condition heldBySuspension() {
        return DSL.exists(DSL.selectOne().from(EVENT_SALES_PAUSE)
                .where(EVENT_SALES_PAUSE.EVENT_ID.eq(EVENT.ID))
                .and(EVENT_SALES_PAUSE.CAUSE.eq(SalesPauseCause.ADMIN_SUSPENSION.name()))
                .and(EVENT_SALES_PAUSE.ENDED_AT.isNull()));
    }
}
