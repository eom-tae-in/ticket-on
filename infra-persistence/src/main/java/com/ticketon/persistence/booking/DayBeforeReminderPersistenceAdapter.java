package com.ticketon.persistence.booking;

import static com.ticketon.persistence.jooq.Tables.BOOKING;
import static com.ticketon.persistence.jooq.Tables.DAY_BEFORE_REMINDER;
import static com.ticketon.persistence.jooq.Tables.EVENT;
import static com.ticketon.persistence.jooq.Tables.EVENT_DATE;
import static com.ticketon.persistence.jooq.Tables.EVENT_SESSION;
import static com.ticketon.persistence.jooq.Tables.TICKET;
import static com.ticketon.persistence.jooq.Tables.TICKET_SESSION;
import static org.jooq.impl.DSL.arrayAggDistinct;
import static org.jooq.impl.DSL.notExists;
import static org.jooq.impl.DSL.selectOne;

import com.ticketon.application.booking.port.out.DayBeforeReminderRepository;
import com.ticketon.application.booking.query.DayBeforeReminder;
import com.ticketon.domain.ticket.TicketParentKind;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import org.jooq.DSLContext;
import org.springframework.stereotype.Component;

/** 공연 전날 리마인더 저장소 어댑터 — day_before_reminder(V56). */
@Component
public class DayBeforeReminderPersistenceAdapter implements DayBeforeReminderRepository {

    private final DSLContext dsl;

    public DayBeforeReminderPersistenceAdapter(DSLContext dsl) {
        this.dsl = dsl;
    }

    @Override
    public List<DayBeforeReminder> findUnsentFor(LocalDate sessionDate) {
        return dsl.select(EVENT_SESSION.EVENT_ID, EVENT_SESSION.ID, BOOKING.AUDIENCE_ACCOUNT_ID, arrayAggDistinct(BOOKING.ID))
                .from(EVENT_DATE)
                .join(EVENT).on(EVENT.ID.eq(EVENT_DATE.EVENT_ID))
                .join(EVENT_SESSION).on(EVENT_SESSION.DATE_ID.eq(EVENT_DATE.ID))
                .join(TICKET_SESSION).on(TICKET_SESSION.SESSION_ID.eq(EVENT_SESSION.ID))
                .join(TICKET).on(TICKET.ID.eq(TICKET_SESSION.TICKET_ID))
                .join(BOOKING).on(BOOKING.ID.eq(TICKET.PARENT_ID))
                .where(EVENT_DATE.CALENDAR_DATE.eq(sessionDate))
                .and(EVENT_DATE.DELETED_AT.isNull())
                .and(EVENT.DELETED_AT.isNull())
                .and(EVENT.PLAN_DRAFT_OF.isNull())
                .and(EVENT_SESSION.CANCELLED_AT.isNull())
                .and(EVENT_SESSION.DELETED_AT.isNull())
                .and(TICKET.PARENT_KIND.eq(TicketParentKind.BOOKING.name()))
                .and(TICKET.CANCELLED_AT.isNull())
                .and(TICKET_SESSION.FORFEITED_AT.isNull())
                .and(notExists(selectOne().from(DAY_BEFORE_REMINDER)
                        .where(DAY_BEFORE_REMINDER.SESSION_ID.eq(EVENT_SESSION.ID))
                        .and(DAY_BEFORE_REMINDER.AUDIENCE_ACCOUNT_ID.eq(BOOKING.AUDIENCE_ACCOUNT_ID))
                        .and(DAY_BEFORE_REMINDER.SESSION_DATE.eq(sessionDate))))
                .groupBy(EVENT_SESSION.EVENT_ID, EVENT_SESSION.ID, BOOKING.AUDIENCE_ACCOUNT_ID)
                .orderBy(EVENT_SESSION.EVENT_ID, EVENT_SESSION.ID, BOOKING.AUDIENCE_ACCOUNT_ID)
                .fetch(row -> new DayBeforeReminder(row.value1(), row.value2(), row.value3(), List.of(row.value4())));
    }

    @Override
    public boolean recordSent(DayBeforeReminder reminder, LocalDate sessionDate, Instant sentAt) {
        return dsl.insertInto(DAY_BEFORE_REMINDER)
                .set(DAY_BEFORE_REMINDER.SESSION_ID, reminder.sessionId())
                .set(DAY_BEFORE_REMINDER.AUDIENCE_ACCOUNT_ID, reminder.audienceAccountId())
                .set(DAY_BEFORE_REMINDER.SESSION_DATE, sessionDate)
                .set(DAY_BEFORE_REMINDER.SENT_AT, sentAt.atOffset(ZoneOffset.UTC))
                .onConflictDoNothing()
                .execute() == 1;
    }

    @Override
    public void deleteBefore(LocalDate sessionDate) {
        dsl.deleteFrom(DAY_BEFORE_REMINDER).where(DAY_BEFORE_REMINDER.SESSION_DATE.lt(sessionDate)).execute();
    }
}
