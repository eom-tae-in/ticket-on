package com.ticketon.persistence.stats;

import static com.ticketon.persistence.jooq.Tables.ENTRY_RECORD;
import static com.ticketon.persistence.jooq.Tables.EVENT_ENTRANCE;
import static com.ticketon.persistence.jooq.Tables.STAFF_ACCOUNT;
import static com.ticketon.persistence.jooq.Tables.TICKET;
import static com.ticketon.persistence.jooq.Tables.TICKETLESS_ENTRY;
import static com.ticketon.persistence.jooq.Tables.TICKET_SESSION;
import static org.jooq.impl.DSL.count;

import com.ticketon.application.stats.port.out.EntryStatusQueryPort;
import com.ticketon.application.stats.query.ForcedEntry;
import com.ticketon.application.stats.query.TicketlessEntryRow;
import com.ticketon.application.stats.query.TicketsToEnter;
import com.ticketon.domain.checkin.TicketlessEntryReason;
import com.ticketon.domain.ticket.TicketParentKind;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import org.jooq.DSLContext;
import org.springframework.stereotype.Component;

/** 입장 현황 조회 어댑터. */
@Component
public class EntryStatusQueryPersistenceAdapter implements EntryStatusQueryPort {

    private final DSLContext dsl;

    public EntryStatusQueryPersistenceAdapter(DSLContext dsl) {
        this.dsl = dsl;
    }

    @Override
    public TicketsToEnter ticketsToEnter(long sessionId, Instant startsAt) {
        Map<String, Integer> counts = dsl.select(TICKET.PARENT_KIND, count())
                .from(TICKET_SESSION)
                .join(TICKET).on(TICKET.ID.eq(TICKET_SESSION.TICKET_ID))
                .where(TICKET_SESSION.SESSION_ID.eq(sessionId))
                .and(TICKET_SESSION.FORFEITED_AT.isNull())
                .and(TICKET.CANCELLED_AT.isNull().or(TICKET.CANCELLED_AT.ge(startsAt.atOffset(ZoneOffset.UTC))))
                .groupBy(TICKET.PARENT_KIND)
                .fetchMap(TICKET.PARENT_KIND, count());
        return new TicketsToEnter(counts.getOrDefault(TicketParentKind.BOOKING.name(), 0),
                counts.getOrDefault(TicketParentKind.INVITATION.name(), 0));
    }

    @Override
    public List<ForcedEntry> findForcedEntries(long sessionId) {
        return dsl.select(ENTRY_RECORD.ENTERED_AT, ENTRY_RECORD.ENTRANCE_ID, ENTRY_RECORD.TICKET_ID)
                .from(ENTRY_RECORD)
                .where(ENTRY_RECORD.SESSION_ID.eq(sessionId))
                .and(ENTRY_RECORD.FORCED)
                .orderBy(ENTRY_RECORD.ENTERED_AT, ENTRY_RECORD.ID)
                .fetch(row -> new ForcedEntry(row.value1().toInstant(), row.value2(), row.value3()));
    }

    @Override
    public List<TicketlessEntryRow> findTicketlessEntries(long sessionId) {
        return dsl.select(TICKETLESS_ENTRY.ENTERED_AT, TICKETLESS_ENTRY.ENTRANCE_ID, TICKETLESS_ENTRY.HEAD_COUNT, TICKETLESS_ENTRY.REASON,
                        TICKETLESS_ENTRY.REASON_DETAIL, STAFF_ACCOUNT.NICKNAME)
                .from(TICKETLESS_ENTRY)
                .join(STAFF_ACCOUNT).on(STAFF_ACCOUNT.ID.eq(TICKETLESS_ENTRY.STAFF_ACCOUNT_ID))
                .where(TICKETLESS_ENTRY.SESSION_ID.eq(sessionId))
                .orderBy(TICKETLESS_ENTRY.ENTERED_AT, TICKETLESS_ENTRY.ID)
                .fetch(row -> new TicketlessEntryRow(row.value1().toInstant(), row.value2(), row.value3(),
                        TicketlessEntryReason.valueOf(row.value4()), row.value5(), row.value6()));
    }

    @Override
    public Map<Long, String> findEntranceNames(long eventId) {
        return dsl.select(EVENT_ENTRANCE.ID, EVENT_ENTRANCE.NAME)
                .from(EVENT_ENTRANCE)
                .where(EVENT_ENTRANCE.EVENT_ID.eq(eventId))
                .orderBy(EVENT_ENTRANCE.ID)
                .fetchMap(EVENT_ENTRANCE.ID, EVENT_ENTRANCE.NAME);
    }
}
