package com.ticketon.persistence.event;

import static com.ticketon.persistence.jooq.Tables.EVENT;
import static com.ticketon.persistence.jooq.Tables.EVENT_PAGE_TAKEDOWN;

import org.jooq.Condition;
import org.jooq.impl.DSL;

/** 관객이 여는 행사 페이지에 걸리는 조건. */
final class EventPageConditions {

    /** 관리자가 내려 둔 페이지가 아니다. */
    static final Condition PAGE_NOT_TAKEN_DOWN = DSL.notExists(DSL.selectOne().from(EVENT_PAGE_TAKEDOWN)
            .where(EVENT_PAGE_TAKEDOWN.EVENT_ID.eq(EVENT.ID)).and(EVENT_PAGE_TAKEDOWN.RESTORED_AT.isNull()));

    private EventPageConditions() {
    }
}
