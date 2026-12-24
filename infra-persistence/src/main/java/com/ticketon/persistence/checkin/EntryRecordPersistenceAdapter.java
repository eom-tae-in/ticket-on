package com.ticketon.persistence.checkin;

import static com.ticketon.persistence.jooq.Tables.ENTRY_RECORD;
import static com.ticketon.persistence.jooq.Tables.EVENT_ENTRANCE;

import com.ticketon.application.checkin.port.out.EntryRecordRepository;
import com.ticketon.domain.checkin.EntryRecord;
import com.ticketon.domain.checkin.PastEntry;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.jooq.DSLContext;
import org.springframework.stereotype.Component;

/** 입장 기록 저장소(entry_record) 어댑터. */
@Component
public class EntryRecordPersistenceAdapter implements EntryRecordRepository {

    private final DSLContext dsl;

    public EntryRecordPersistenceAdapter(DSLContext dsl) {
        this.dsl = dsl;
    }

    @Override
    public void add(EntryRecord entry) {
        dsl.insertInto(ENTRY_RECORD)
                .set(ENTRY_RECORD.EVENT_ID, entry.eventId())
                .set(ENTRY_RECORD.TICKET_ID, entry.ticketId())
                .set(ENTRY_RECORD.SESSION_ID, entry.sessionId())
                .set(ENTRY_RECORD.ENTRANCE_ID, entry.entranceId())
                .set(ENTRY_RECORD.ENTERED_AT, entry.enteredAt().atOffset(ZoneOffset.UTC))
                .set(ENTRY_RECORD.METHOD, entry.method().name())
                .set(ENTRY_RECORD.FORCED, entry.forced())
                .execute();
    }

    @Override
    public List<PastEntry> findByTicketId(long ticketId) {
        return dsl.select(ENTRY_RECORD.SESSION_ID, ENTRY_RECORD.ENTERED_AT, EVENT_ENTRANCE.NAME)
                .from(ENTRY_RECORD)
                .join(EVENT_ENTRANCE).on(EVENT_ENTRANCE.ID.eq(ENTRY_RECORD.ENTRANCE_ID))
                .where(ENTRY_RECORD.TICKET_ID.eq(ticketId))
                .orderBy(ENTRY_RECORD.ENTERED_AT, ENTRY_RECORD.ID)
                .fetch(row -> new PastEntry(row.value1(), row.value2().toInstant(), row.value3()));
    }

    @Override
    public Map<Long, Set<Long>> findEnteredSessionIds(Collection<Long> ticketIds) {
        return dsl.selectDistinct(ENTRY_RECORD.TICKET_ID, ENTRY_RECORD.SESSION_ID)
                .from(ENTRY_RECORD)
                .where(ENTRY_RECORD.TICKET_ID.in(ticketIds))
                .fetchGroups(ENTRY_RECORD.TICKET_ID, ENTRY_RECORD.SESSION_ID)
                .entrySet().stream()
                .collect(Collectors.toMap(Map.Entry::getKey, entry -> Set.copyOf(entry.getValue())));
    }
}
