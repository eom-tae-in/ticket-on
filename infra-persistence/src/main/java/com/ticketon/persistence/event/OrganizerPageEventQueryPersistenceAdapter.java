package com.ticketon.persistence.event;

import static com.ticketon.persistence.jooq.Tables.EVENT;
import static com.ticketon.persistence.jooq.Tables.EVENT_DATE;
import static com.ticketon.persistence.jooq.Tables.EVENT_SESSION;

import com.ticketon.application.event.port.out.OrganizerPageEventQueryPort;
import com.ticketon.application.event.query.OrganizerPageEvent;
import com.ticketon.domain.event.EventPoster;
import com.ticketon.domain.event.EventStatus;
import com.ticketon.domain.event.EventVisibility;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.impl.DSL;
import org.springframework.stereotype.Component;

/**
 * 주최자 페이지에 보이는 행사 조회. 취소된 행사도 정산이 끝나면 '정산 완료'가 되므로, 전부 취소됐는지는 상태가 아니라 취소되지 않은 회차가 있는지로
 * 가린다.
 */
@Component
public class OrganizerPageEventQueryPersistenceAdapter implements OrganizerPageEventQueryPort {

    private static final Set<String> PAST = Set.of(EventStatus.ENDED.name(), EventStatus.SETTLED.name());

    private final DSLContext dsl;

    public OrganizerPageEventQueryPersistenceAdapter(DSLContext dsl) {
        this.dsl = dsl;
    }

    @Override
    public List<OrganizerPageEvent> findEvents(long organizerId) {
        Field<LocalDate> firstDate = DSL.min(EVENT_DATE.CALENDAR_DATE);
        Field<LocalDate> lastDate = DSL.max(EVENT_DATE.CALENDAR_DATE);
        List<OrganizerPageEvent> events = dsl.select(EVENT.PUBLIC_ADDRESS, EVENT.TITLE, EVENT.POSTER_FILE_KEY, EVENT.VENUE_NAME, EVENT.STATUS,
                        firstDate, lastDate)
                .from(EVENT)
                .join(EVENT_SESSION).on(EVENT_SESSION.EVENT_ID.eq(EVENT.ID))
                .join(EVENT_DATE).on(EVENT_DATE.ID.eq(EVENT_SESSION.DATE_ID))
                .where(listedOf(organizerId))
                .groupBy(EVENT.ID)
                .orderBy(firstDate, EVENT.ID)
                .fetch(row -> new OrganizerPageEvent(row.value1(), row.value2(), row.value3() == null ? null : new EventPoster(row.value3()),
                        row.value6(), row.value7(), row.value4(), PAST.contains(row.value5())));
        Comparator<OrganizerPageEvent> recentFirst = Comparator.comparing(OrganizerPageEvent::lastDate).reversed();
        return events.stream()
                .sorted(Comparator.comparing(OrganizerPageEvent::past)
                        .thenComparing((one, other) -> one.past() ? recentFirst.compare(one, other) : 0))
                .toList();
    }

    @Override
    public int countPastEvents(long organizerId) {
        return dsl.select(DSL.countDistinct(EVENT.ID))
                .from(EVENT)
                .join(EVENT_SESSION).on(EVENT_SESSION.EVENT_ID.eq(EVENT.ID))
                .where(listedOf(organizerId))
                .and(EVENT.STATUS.in(PAST))
                .fetchSingle()
                .value1();
    }

    private static Condition listedOf(long organizerId) {
        return EVENT.ORGANIZER_ID.eq(organizerId)
                .and(EVENT.VISIBILITY.eq(EventVisibility.PUBLIC.name()))
                .and(EVENT.STATUS.notIn(EventStatus.DRAFT.name(), EventStatus.CANCELLED.name()))
                .and(EVENT.DELETED_AT.isNull())
                .and(EVENT.PLAN_DRAFT_OF.isNull())
                .and(EventPageConditions.PAGE_NOT_TAKEN_DOWN)
                .and(EVENT_SESSION.CANCELLED_AT.isNull())
                .and(EVENT_SESSION.DELETED_AT.isNull());
    }
}
