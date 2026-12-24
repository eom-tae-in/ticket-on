package com.ticketon.persistence.event;

import static com.ticketon.persistence.jooq.Tables.EVENT_REPORT;

import com.ticketon.application.event.port.out.EventReportRepository;
import com.ticketon.domain.event.EventReport;
import com.ticketon.domain.event.EventReportReason;
import com.ticketon.domain.event.EventReportStatus;
import com.ticketon.persistence.jooq.tables.records.EventReportRecord;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.jooq.DSLContext;
import org.jooq.SelectSeekStep2;
import org.springframework.stereotype.Component;

/** 신고 저장소(event_report — V53) 어댑터. */
@Component
public class EventReportPersistenceAdapter implements EventReportRepository {

    private final DSLContext dsl;

    public EventReportPersistenceAdapter(DSLContext dsl) {
        this.dsl = dsl;
    }

    @Override
    public boolean add(EventReport newReport) {
        if (newReport.id().isPresent()) {
            throw new IllegalArgumentException("이미 저장된 신고입니다: " + newReport.id().getAsLong());
        }
        return dsl.insertInto(EVENT_REPORT)
                .set(EVENT_REPORT.EVENT_ID, newReport.eventId())
                .set(EVENT_REPORT.AUDIENCE_ACCOUNT_ID, newReport.audienceAccountId())
                .set(EVENT_REPORT.REASON, newReport.reason().name())
                .set(EVENT_REPORT.CONTENT, newReport.content().orElse(null))
                .set(EVENT_REPORT.RECEIVED_AT, newReport.receivedAt().atOffset(ZoneOffset.UTC))
                .set(EVENT_REPORT.STATUS, newReport.status().name())
                .onConflictDoNothing()
                .execute() == 1;
    }

    @Override
    public List<EventReport> findPending(long eventId) {
        return pending(eventId).fetch(EventReportPersistenceAdapter::toReport);
    }

    @Override
    public List<EventReport> findPendingForUpdate(long eventId) {
        return pending(eventId).forUpdate().fetch(EventReportPersistenceAdapter::toReport);
    }

    @Override
    public void update(EventReport closed) {
        long reportId = closed.id().orElseThrow();
        int updated = dsl.update(EVENT_REPORT)
                .set(EVENT_REPORT.STATUS, closed.status().name())
                .set(EVENT_REPORT.CLOSED_AT, closed.closedAt().map(at -> at.atOffset(ZoneOffset.UTC)).orElse(null))
                .where(EVENT_REPORT.ID.eq(reportId))
                .execute();
        if (updated == 0) {
            throw new IllegalArgumentException("표에 없는 신고입니다: " + reportId);
        }
    }

    private SelectSeekStep2<EventReportRecord, ?, Long> pending(long eventId) {
        return dsl.selectFrom(EVENT_REPORT)
                .where(EVENT_REPORT.EVENT_ID.eq(eventId))
                .and(EVENT_REPORT.STATUS.eq(EventReportStatus.RECEIVED.name()))
                .orderBy(EVENT_REPORT.RECEIVED_AT, EVENT_REPORT.ID);
    }

    private static EventReport toReport(EventReportRecord row) {
        Instant closedAt = row.getClosedAt() == null ? null : row.getClosedAt().toInstant();
        return EventReport.restore(row.getId(), row.getEventId(), row.getAudienceAccountId(), EventReportReason.valueOf(row.getReason()),
                row.getContent(), row.getReceivedAt().toInstant(), EventReportStatus.valueOf(row.getStatus()), closedAt);
    }
}
