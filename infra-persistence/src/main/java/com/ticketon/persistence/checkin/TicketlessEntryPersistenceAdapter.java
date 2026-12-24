package com.ticketon.persistence.checkin;

import static com.ticketon.persistence.jooq.Tables.TICKETLESS_ENTRY;

import com.ticketon.application.checkin.port.out.TicketlessEntryRepository;
import com.ticketon.domain.checkin.TicketlessEntry;
import java.time.ZoneOffset;
import org.jooq.DSLContext;
import org.springframework.stereotype.Component;

/** 티켓 없는 입장 기록 저장소(ticketless_entry) 어댑터. */
@Component
public class TicketlessEntryPersistenceAdapter implements TicketlessEntryRepository {

    private final DSLContext dsl;

    public TicketlessEntryPersistenceAdapter(DSLContext dsl) {
        this.dsl = dsl;
    }

    @Override
    public void add(TicketlessEntry entry) {
        dsl.insertInto(TICKETLESS_ENTRY)
                .set(TICKETLESS_ENTRY.EVENT_ID, entry.eventId())
                .set(TICKETLESS_ENTRY.SESSION_ID, entry.sessionId())
                .set(TICKETLESS_ENTRY.ENTRANCE_ID, entry.entranceId())
                .set(TICKETLESS_ENTRY.ENTERED_AT, entry.enteredAt().atOffset(ZoneOffset.UTC))
                .set(TICKETLESS_ENTRY.HEAD_COUNT, entry.headCount())
                .set(TICKETLESS_ENTRY.REASON, entry.reason().name())
                .set(TICKETLESS_ENTRY.REASON_DETAIL, entry.reasonDetail())
                .set(TICKETLESS_ENTRY.STAFF_ACCOUNT_ID, entry.staffAccountId())
                .execute();
    }
}
