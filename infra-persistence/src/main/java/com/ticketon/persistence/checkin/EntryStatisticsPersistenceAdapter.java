package com.ticketon.persistence.checkin;

import static com.ticketon.persistence.jooq.Tables.ENTRANCE_ENTRY_STATISTICS;
import static com.ticketon.persistence.jooq.Tables.ENTRY_RECORD;
import static com.ticketon.persistence.jooq.Tables.SESSION_ENTRY_STATISTICS;
import static com.ticketon.persistence.jooq.Tables.TICKET;
import static com.ticketon.persistence.jooq.Tables.TICKETLESS_ENTRY;
import static org.jooq.impl.DSL.coalesce;
import static org.jooq.impl.DSL.count;
import static org.jooq.impl.DSL.countDistinct;
import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.inline;
import static org.jooq.impl.DSL.rowNumber;
import static org.jooq.impl.DSL.select;
import static org.jooq.impl.DSL.sum;

import com.ticketon.application.checkin.port.out.EntryStatisticsRepository;
import com.ticketon.application.checkin.query.SessionEntryCounts;
import com.ticketon.application.checkin.query.SessionEntryCounts.EntranceMinute;
import com.ticketon.domain.ticket.TicketParentKind;
import java.time.OffsetDateTime;
import java.util.List;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.Record4;
import org.jooq.Record5;
import org.jooq.Select;
import org.jooq.impl.SQLDataType;
import org.springframework.stereotype.Component;

/** 입장 집계 어댑터. 확정할 때와 화면에 보일 때 같은 질의로 세므로 기록을 지운 앞뒤의 숫자가 같다. */
@Component
public class EntryStatisticsPersistenceAdapter implements EntryStatisticsRepository {

    private final DSLContext dsl;

    public EntryStatisticsPersistenceAdapter(DSLContext dsl) {
        this.dsl = dsl;
    }

    @Override
    public SessionEntryCounts countsOf(long sessionId) {
        boolean settled = dsl.fetchExists(SESSION_ENTRY_STATISTICS, SESSION_ENTRY_STATISTICS.SESSION_ID.eq(sessionId));
        Record4<Integer, Integer, Integer, Integer> totals = dsl.fetchSingle(settled
                ? select(SESSION_ENTRY_STATISTICS.BOOKED_ENTERED_COUNT, SESSION_ENTRY_STATISTICS.INVITED_ENTERED_COUNT,
                        SESSION_ENTRY_STATISTICS.TICKETLESS_ENTRY_COUNT, SESSION_ENTRY_STATISTICS.TICKETLESS_HEAD_COUNT)
                        .from(SESSION_ENTRY_STATISTICS).where(SESSION_ENTRY_STATISTICS.SESSION_ID.eq(sessionId))
                : totalsOf(sessionId));
        Select<Record5<Long, Long, OffsetDateTime, Integer, Integer>> minutes = settled
                ? select(ENTRANCE_ENTRY_STATISTICS.SESSION_ID, ENTRANCE_ENTRY_STATISTICS.ENTRANCE_ID, ENTRANCE_ENTRY_STATISTICS.ENTERED_MINUTE,
                        ENTRANCE_ENTRY_STATISTICS.ENTERED_COUNT, ENTRANCE_ENTRY_STATISTICS.FORCED_COUNT)
                        .from(ENTRANCE_ENTRY_STATISTICS).where(ENTRANCE_ENTRY_STATISTICS.SESSION_ID.eq(sessionId))
                : minutesOf(sessionId);
        return new SessionEntryCounts(totals.value1(), totals.value2(), totals.value3(), totals.value4(),
                dsl.fetch(minutes).map(row -> new EntranceMinute(row.value2(), row.value3().toInstant(), row.value4(), row.value5())), settled);
    }

    @Override
    public List<Long> findEventIdsWithRecords() {
        return dsl.select(ENTRY_RECORD.EVENT_ID).from(ENTRY_RECORD)
                .union(select(TICKETLESS_ENTRY.EVENT_ID).from(TICKETLESS_ENTRY))
                .orderBy(1)
                .fetch(ENTRY_RECORD.EVENT_ID);
    }

    @Override
    public void settleAndDeleteRecords(long eventId) {
        List<Long> sessionIds = dsl.select(ENTRY_RECORD.SESSION_ID).from(ENTRY_RECORD).where(ENTRY_RECORD.EVENT_ID.eq(eventId))
                .union(select(TICKETLESS_ENTRY.SESSION_ID).from(TICKETLESS_ENTRY).where(TICKETLESS_ENTRY.EVENT_ID.eq(eventId)))
                .fetch(ENTRY_RECORD.SESSION_ID);
        for (long sessionId : sessionIds) {
            Record4<Integer, Integer, Integer, Integer> totals = dsl.fetchSingle(totalsOf(sessionId));
            dsl.insertInto(SESSION_ENTRY_STATISTICS, SESSION_ENTRY_STATISTICS.SESSION_ID, SESSION_ENTRY_STATISTICS.EVENT_ID,
                            SESSION_ENTRY_STATISTICS.BOOKED_ENTERED_COUNT, SESSION_ENTRY_STATISTICS.INVITED_ENTERED_COUNT,
                            SESSION_ENTRY_STATISTICS.TICKETLESS_ENTRY_COUNT, SESSION_ENTRY_STATISTICS.TICKETLESS_HEAD_COUNT)
                    .values(sessionId, eventId, totals.value1(), totals.value2(), totals.value3(), totals.value4())
                    .execute();
            dsl.insertInto(ENTRANCE_ENTRY_STATISTICS, ENTRANCE_ENTRY_STATISTICS.SESSION_ID, ENTRANCE_ENTRY_STATISTICS.ENTRANCE_ID,
                            ENTRANCE_ENTRY_STATISTICS.ENTERED_MINUTE, ENTRANCE_ENTRY_STATISTICS.ENTERED_COUNT,
                            ENTRANCE_ENTRY_STATISTICS.FORCED_COUNT)
                    .select(minutesOf(sessionId))
                    .execute();
        }
        dsl.deleteFrom(ENTRY_RECORD).where(ENTRY_RECORD.EVENT_ID.eq(eventId)).execute();
        dsl.deleteFrom(TICKETLESS_ENTRY).where(TICKETLESS_ENTRY.EVENT_ID.eq(eventId)).execute();
    }

    private static Select<Record4<Integer, Integer, Integer, Integer>> totalsOf(long sessionId) {
        return select(enteredTickets(sessionId, TicketParentKind.BOOKING), enteredTickets(sessionId, TicketParentKind.INVITATION),
                        field(select(count()).from(TICKETLESS_ENTRY).where(TICKETLESS_ENTRY.SESSION_ID.eq(sessionId))),
                        field(select(coalesce(sum(TICKETLESS_ENTRY.HEAD_COUNT), inline(0)).cast(SQLDataType.INTEGER))
                                .from(TICKETLESS_ENTRY).where(TICKETLESS_ENTRY.SESSION_ID.eq(sessionId))));
    }

    private static Field<Integer> enteredTickets(long sessionId, TicketParentKind kind) {
        return field(select(countDistinct(ENTRY_RECORD.TICKET_ID))
                .from(ENTRY_RECORD)
                .join(TICKET).on(TICKET.ID.eq(ENTRY_RECORD.TICKET_ID))
                .where(ENTRY_RECORD.SESSION_ID.eq(sessionId))
                .and(TICKET.PARENT_KIND.eq(kind.name())));
    }

    private static Select<Record5<Long, Long, OffsetDateTime, Integer, Integer>> minutesOf(long sessionId) {
        var entries = select(ENTRY_RECORD.SESSION_ID, ENTRY_RECORD.ENTRANCE_ID, ENTRY_RECORD.FORCED,
                field("date_trunc('minute', {0})", SQLDataType.TIMESTAMPWITHTIMEZONE, ENTRY_RECORD.ENTERED_AT).as("minute"),
                rowNumber().over().partitionBy(ENTRY_RECORD.TICKET_ID).orderBy(ENTRY_RECORD.ENTERED_AT, ENTRY_RECORD.ID).as("nth"))
                .from(ENTRY_RECORD)
                .where(ENTRY_RECORD.SESSION_ID.eq(sessionId))
                .asTable("entries");
        Field<OffsetDateTime> minute = entries.field("minute", SQLDataType.TIMESTAMPWITHTIMEZONE);
        return select(entries.field(ENTRY_RECORD.SESSION_ID), entries.field(ENTRY_RECORD.ENTRANCE_ID), minute,
                count().filterWhere(entries.field("nth", Integer.class).eq(1)), count().filterWhere(entries.field(ENTRY_RECORD.FORCED)))
                .from(entries)
                .groupBy(entries.field(ENTRY_RECORD.SESSION_ID), entries.field(ENTRY_RECORD.ENTRANCE_ID), minute);
    }
}
