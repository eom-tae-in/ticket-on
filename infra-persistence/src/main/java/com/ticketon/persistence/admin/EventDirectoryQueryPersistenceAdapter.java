package com.ticketon.persistence.admin;

import static com.ticketon.persistence.jooq.Tables.EVENT;
import static com.ticketon.persistence.jooq.Tables.EVENT_CATEGORY;
import static com.ticketon.persistence.jooq.Tables.EVENT_PAGE_TAKEDOWN;
import static com.ticketon.persistence.jooq.Tables.ORGANIZER;
import static org.jooq.impl.DSL.count;
import static org.jooq.impl.DSL.exists;
import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.max;
import static org.jooq.impl.DSL.noCondition;
import static org.jooq.impl.DSL.notExists;
import static org.jooq.impl.DSL.selectOne;

import com.ticketon.application.admin.port.out.EventDirectoryQueryPort;
import com.ticketon.application.admin.query.EventDirectoryFilter;
import com.ticketon.application.admin.query.EventDirectoryPage;
import com.ticketon.application.admin.query.ListedEvent;
import com.ticketon.application.admin.query.OtherGenre;
import com.ticketon.domain.event.EventStatus;
import com.ticketon.domain.event.EventType;
import com.ticketon.domain.event.EventVisibility;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.springframework.stereotype.Component;

/** 관리자 행사 목록과 "기타" 장르({@link EventDirectoryQueryPort}). */
@Component
class EventDirectoryQueryPersistenceAdapter implements EventDirectoryQueryPort {

    private static final Condition TAKEN_DOWN = exists(selectOne().from(EVENT_PAGE_TAKEDOWN)
            .where(EVENT_PAGE_TAKEDOWN.EVENT_ID.eq(EVENT.ID)).and(EVENT_PAGE_TAKEDOWN.RESTORED_AT.isNull()));

    private final DSLContext dsl;

    EventDirectoryQueryPersistenceAdapter(DSLContext dsl) {
        this.dsl = dsl;
    }

    @Override
    public EventDirectoryPage find(EventDirectoryFilter filter, String keyword, int offset, int limit) {
        Map<EventDirectoryFilter, Integer> counts = new EnumMap<>(EventDirectoryFilter.class);
        for (EventDirectoryFilter each : EventDirectoryFilter.values()) {
            counts.put(each, dsl.fetchCount(EVENT, matching(each)));
        }
        Condition listed = matching(filter).and(keyword == null ? noCondition()
                : EVENT.TITLE.containsIgnoreCase(keyword).or(ORGANIZER.NAME.containsIgnoreCase(keyword)));
        Field<Boolean> takenDown = field(TAKEN_DOWN).as("taken_down");
        Field<LocalDate> firstDate = EventDates.first();
        Field<LocalDate> lastDate = EventDates.last();
        List<ListedEvent> events = dsl.select(EVENT.ID, EVENT.PUBLIC_ADDRESS, EVENT.TITLE, ORGANIZER.ID, ORGANIZER.NAME, EVENT.STATUS,
                        EVENT.VISIBILITY, EVENT.GENRE_NAME, takenDown, firstDate, lastDate)
                .from(EVENT)
                .join(ORGANIZER).on(ORGANIZER.ID.eq(EVENT.ORGANIZER_ID))
                .where(listed)
                .orderBy(EVENT.ID.desc())
                .limit(limit)
                .offset(offset)
                .fetch(row -> new ListedEvent(row.value1(), row.value2(), row.value3(), row.value4(), row.value5(),
                        EventStatus.valueOf(row.value6()), EventVisibility.valueOf(row.value7()), row.value8(), row.value9(), row.value10(),
                        row.value11()));
        return new EventDirectoryPage(events, dsl.fetchCount(EVENT.join(ORGANIZER).on(ORGANIZER.ID.eq(EVENT.ORGANIZER_ID)), listed), counts);
    }

    private static Condition matching(EventDirectoryFilter filter) {
        Condition existing = EVENT.DELETED_AT.isNull().and(EVENT.PLAN_DRAFT_OF.isNull());
        return switch (filter) {
            case ALL -> existing;
            case ON_SALE -> existing.and(EVENT.STATUS.eq(EventStatus.ON_SALE.name()));
            case SALES_PAUSED -> existing.and(EVENT.STATUS.eq(EventStatus.SALES_PAUSED.name()));
            case TAKEN_DOWN -> existing.and(TAKEN_DOWN);
            case OTHER_CATEGORY -> existing.and(EVENT.GENRE_NAME.isNotNull());
        };
    }

    @Override
    public List<OtherGenre> findOtherGenres() {
        return dsl.select(EVENT.EVENT_TYPE, EVENT.GENRE_NAME, count(), max(EVENT.LAST_MODIFIED_AT))
                .from(EVENT)
                .where(matching(EventDirectoryFilter.OTHER_CATEGORY))
                .and(notExists(selectOne().from(EVENT_CATEGORY)
                        .where(EVENT_CATEGORY.EVENT_TYPE.eq(EVENT.EVENT_TYPE)).and(EVENT_CATEGORY.NAME.eq(EVENT.GENRE_NAME))))
                .groupBy(EVENT.EVENT_TYPE, EVENT.GENRE_NAME)
                .orderBy(count().desc(), EVENT.GENRE_NAME)
                .fetch(row -> new OtherGenre(EventType.valueOf(row.value1()), row.value2(), row.value3(), row.value4().toInstant()));
    }
}
