package com.ticketon.persistence.event;

import static com.ticketon.persistence.jooq.Tables.EVENT;
import static com.ticketon.persistence.jooq.Tables.EVENT_DATE;
import static com.ticketon.persistence.jooq.Tables.EVENT_OPEN_ALERT;
import static com.ticketon.persistence.jooq.Tables.EVENT_PAGE_TAKEDOWN;
import static org.jooq.impl.DSL.exists;
import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.min;
import static org.jooq.impl.DSL.not;
import static org.jooq.impl.DSL.select;
import static org.jooq.impl.DSL.selectOne;

import com.ticketon.application.event.port.out.OpenAlertRepository;
import com.ticketon.application.event.query.DueOpenAlert;
import com.ticketon.application.event.query.DueOpenAlert.Cause;
import com.ticketon.application.event.query.OpenAlertKey;
import com.ticketon.application.event.query.RequestedOpenAlert;
import com.ticketon.domain.event.EventStatus;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.springframework.stereotype.Component;

/** 오픈 알림 신청 저장소 어댑터 — event_open_alert(V55). */
@Component
public class OpenAlertPersistenceAdapter implements OpenAlertRepository {

    private static final Condition PENDING = EVENT_OPEN_ALERT.SENT_AT.isNull();

    /** 관리자가 페이지를 내려 둔 행사는 링크가 열리지 않으므로 다시 올린 뒤에 알린다. */
    private static final Condition PAGE_TAKEN_DOWN = exists(selectOne().from(EVENT_PAGE_TAKEDOWN)
            .where(EVENT_PAGE_TAKEDOWN.EVENT_ID.eq(EVENT.ID)).and(EVENT_PAGE_TAKEDOWN.RESTORED_AT.isNull()));
    private static final Condition DUE = PENDING.and(EVENT.DELETED_AT.isNotNull()
            .or(EVENT.STATUS.eq(EventStatus.CANCELLED.name()))
            .or(EVENT.STATUS.eq(EventStatus.ON_SALE.name()).and(not(PAGE_TAKEN_DOWN))));

    private final DSLContext dsl;

    public OpenAlertPersistenceAdapter(DSLContext dsl) {
        this.dsl = dsl;
    }

    @Override
    public void add(long eventId, long audienceAccountId, Instant requestedAt) {
        dsl.insertInto(EVENT_OPEN_ALERT)
                .set(EVENT_OPEN_ALERT.EVENT_ID, eventId)
                .set(EVENT_OPEN_ALERT.AUDIENCE_ACCOUNT_ID, audienceAccountId)
                .set(EVENT_OPEN_ALERT.REQUESTED_AT, requestedAt.atOffset(ZoneOffset.UTC))
                .onConflictDoNothing()
                .execute();
    }

    @Override
    public void remove(long eventId, long audienceAccountId) {
        dsl.deleteFrom(EVENT_OPEN_ALERT).where(isAlert(eventId, audienceAccountId)).and(PENDING).execute();
    }

    @Override
    public boolean isRequested(long eventId, long audienceAccountId) {
        return dsl.fetchExists(EVENT_OPEN_ALERT, isAlert(eventId, audienceAccountId).and(PENDING));
    }

    @Override
    public List<RequestedOpenAlert> findRequestedBy(long audienceAccountId) {
        return dsl.select(EVENT.PUBLIC_ADDRESS, EVENT.TITLE, EVENT.BOOKING_OPENS_AT)
                .from(EVENT_OPEN_ALERT)
                .join(EVENT).on(EVENT.ID.eq(EVENT_OPEN_ALERT.EVENT_ID))
                .where(EVENT_OPEN_ALERT.AUDIENCE_ACCOUNT_ID.eq(audienceAccountId))
                .and(PENDING)
                .and(EVENT.DELETED_AT.isNull())
                .and(EVENT.STATUS.in(EventStatus.AWAITING_OPEN.name(), EventStatus.SALES_PAUSED.name()))
                .orderBy(EVENT.BOOKING_OPENS_AT.asc().nullsLast(), EVENT.ID)
                .fetch(row -> new RequestedOpenAlert(row.value1(), row.value2(), instantOf(row.value3())));
    }

    @Override
    public int countRequests(long eventId) {
        return dsl.fetchCount(EVENT_OPEN_ALERT, EVENT_OPEN_ALERT.EVENT_ID.eq(eventId));
    }

    @Override
    public List<OpenAlertKey> findDue() {
        return dsl.select(EVENT_OPEN_ALERT.EVENT_ID, EVENT_OPEN_ALERT.AUDIENCE_ACCOUNT_ID)
                .from(EVENT_OPEN_ALERT)
                .join(EVENT).on(EVENT.ID.eq(EVENT_OPEN_ALERT.EVENT_ID))
                .where(DUE)
                .orderBy(EVENT_OPEN_ALERT.REQUESTED_AT, EVENT_OPEN_ALERT.EVENT_ID, EVENT_OPEN_ALERT.AUDIENCE_ACCOUNT_ID)
                .fetch(row -> new OpenAlertKey(row.value1(), row.value2()));
    }

    @Override
    public Optional<DueOpenAlert> lockDue(OpenAlertKey key) {
        Field<LocalDate> firstDate = field(select(min(EVENT_DATE.CALENDAR_DATE)).from(EVENT_DATE)
                .where(EVENT_DATE.EVENT_ID.eq(EVENT.ID)).and(EVENT_DATE.DELETED_AT.isNull()));
        return dsl.select(EVENT.STATUS, EVENT.DELETED_AT, EVENT.TITLE, EVENT.PUBLIC_ADDRESS, EVENT.VENUE_NAME, firstDate)
                .from(EVENT_OPEN_ALERT)
                .join(EVENT).on(EVENT.ID.eq(EVENT_OPEN_ALERT.EVENT_ID))
                .where(isAlert(key.eventId(), key.audienceAccountId()))
                .and(DUE)
                .forUpdate().of(EVENT_OPEN_ALERT).skipLocked()
                .fetchOptional(row -> new DueOpenAlert(key.eventId(), key.audienceAccountId(), causeOf(row.value1(), row.value2()),
                        row.value3(), row.value4(), row.value5(), row.value6()));
    }

    @Override
    public void markSent(OpenAlertKey key, Instant sentAt) {
        dsl.update(EVENT_OPEN_ALERT)
                .set(EVENT_OPEN_ALERT.SENT_AT, sentAt.atOffset(ZoneOffset.UTC))
                .where(isAlert(key.eventId(), key.audienceAccountId()))
                .execute();
    }

    private static Cause causeOf(String status, OffsetDateTime deletedAt) {
        if (deletedAt != null) {
            return Cause.DELETED;
        }
        return EventStatus.valueOf(status) == EventStatus.CANCELLED ? Cause.CANCELLED : Cause.OPENED;
    }

    private static Condition isAlert(long eventId, long audienceAccountId) {
        return EVENT_OPEN_ALERT.EVENT_ID.eq(eventId).and(EVENT_OPEN_ALERT.AUDIENCE_ACCOUNT_ID.eq(audienceAccountId));
    }

    private static Instant instantOf(OffsetDateTime time) {
        return time == null ? null : time.toInstant();
    }
}
