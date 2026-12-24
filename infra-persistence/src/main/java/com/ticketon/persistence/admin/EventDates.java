package com.ticketon.persistence.admin;

import static com.ticketon.persistence.jooq.Tables.EVENT;
import static com.ticketon.persistence.jooq.Tables.EVENT_DATE;
import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.max;
import static org.jooq.impl.DSL.min;
import static org.jooq.impl.DSL.select;

import java.time.LocalDate;
import org.jooq.AggregateFunction;
import org.jooq.Field;

/** 행사의 첫 날짜와 마지막 날짜 — 목록에 보이는 기간. 바깥 질의에 {@code event}가 있어야 한다. 날짜를 정하지 않았으면 null이다. */
final class EventDates {

    private EventDates() {
    }

    static Field<LocalDate> first() {
        return dateOf(min(EVENT_DATE.CALENDAR_DATE)).as("first_date");
    }

    static Field<LocalDate> last() {
        return dateOf(max(EVENT_DATE.CALENDAR_DATE)).as("last_date");
    }

    private static Field<LocalDate> dateOf(AggregateFunction<LocalDate> aggregate) {
        return field(select(aggregate).from(EVENT_DATE).where(EVENT_DATE.EVENT_ID.eq(EVENT.ID)).and(EVENT_DATE.DELETED_AT.isNull()));
    }
}
