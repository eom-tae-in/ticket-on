package com.ticketon.persistence.event;

import static com.ticketon.persistence.jooq.Tables.EVENT;
import static com.ticketon.persistence.jooq.Tables.EVENT_DATE;
import static com.ticketon.persistence.jooq.Tables.EVENT_SEAT;
import static com.ticketon.persistence.jooq.Tables.EVENT_SESSION;
import static com.ticketon.persistence.jooq.Tables.QUANTITY_ZONE_STOCK;
import static com.ticketon.persistence.jooq.Tables.SEAT_STOCK;

import com.ticketon.application.event.port.out.OrganizerEventListQueryPort;
import com.ticketon.application.event.query.EventSalesTally;
import com.ticketon.application.event.query.OrganizerEventSummary;
import com.ticketon.domain.event.EventPoster;
import com.ticketon.domain.event.EventStatus;
import com.ticketon.domain.event.EventWizardStep;
import com.ticketon.domain.inventory.SeatSaleStatus;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import org.jooq.AggregateFunction;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.impl.DSL;
import org.springframework.stereotype.Component;

/**
 * 내 행사 목록 조회 어댑터 — 행사 표(event — V19 · V21)의 지우지 않은 줄과, 일정의 날짜 표(event_date — V24)에서 지우지 않은 날짜의 처음 · 끝을
 * 한 문장으로 읽어 목록에 쓸 칸만 돌려준다. 도메인 객체를 만들지 않는다. 날짜의 처음 · 끝은 행사마다의 부분 질의로 세며, 지우지 않은 날짜의 유일
 * 색인(event_date_event_calendar_date_ux — 행사 id, 날짜)이 받친다. 회차 수와 판매 수는 취소되지 않은 회차의 재고(V29)에서 센다.
 */
@Component
public class OrganizerEventListQueryPersistenceAdapter implements OrganizerEventListQueryPort {

    private final DSLContext dsl;

    public OrganizerEventListQueryPersistenceAdapter(DSLContext dsl) {
        this.dsl = dsl;
    }

    @Override
    public List<OrganizerEventSummary> eventsOf(long organizerId) {
        Field<LocalDate> firstDate = scheduleDate(DSL.min(EVENT_DATE.CALENDAR_DATE)).as("first_date");
        Field<LocalDate> lastDate = scheduleDate(DSL.max(EVENT_DATE.CALENDAR_DATE)).as("last_date");
        Field<Integer> sessionCount = DSL.field(DSL.selectCount().from(EVENT_SESSION).where(openSession())).as("session_count");
        Field<Integer> sellableSeats = seatCount(SEAT_STOCK.STATUS.notIn(SeatSaleStatus.EXCLUDED.name(), SeatSaleStatus.INVITED.name()))
                .as("sellable_seats");
        Field<Integer> soldSeats = seatCount(SEAT_STOCK.STATUS.eq(SeatSaleStatus.SOLD.name())).as("sold_seats");
        Field<Integer> invitedSeats = seatCount(SEAT_STOCK.STATUS.eq(SeatSaleStatus.INVITED.name())).as("invited_seats");
        Field<Integer> sellableQuantity = quantitySum(QUANTITY_ZONE_STOCK.CAPACITY.minus(
                DSL.greatest(QUANTITY_ZONE_STOCK.STAFF_RESERVED_COUNT, QUANTITY_ZONE_STOCK.INVITED_COUNT))).as("sellable_quantity");
        Field<Integer> soldQuantity = quantitySum(QUANTITY_ZONE_STOCK.SOLD_COUNT).as("sold_quantity");
        Field<Integer> invitedQuantity = quantitySum(QUANTITY_ZONE_STOCK.INVITED_COUNT).as("invited_quantity");
        return dsl.select(EVENT.ID, EVENT.TITLE, EVENT.STATUS, EVENT.WIZARD_PROGRESS_STEP, EVENT.LAST_MODIFIED_AT,
                        EVENT.POSTER_FILE_KEY, EVENT.VENUE_NAME, EVENT.BOOKING_OPENS_AT, firstDate, lastDate, sessionCount, sellableSeats,
                        soldSeats, invitedSeats, sellableQuantity, soldQuantity, invitedQuantity)
                .from(EVENT)
                .where(EVENT.ORGANIZER_ID.eq(organizerId))
                .and(EVENT.DELETED_AT.isNull())
                .and(EVENT.PLAN_DRAFT_OF.isNull())
                .orderBy(EVENT.ID)
                .fetch(row -> new OrganizerEventSummary(row.value1(), row.value2(), EventStatus.valueOf(row.value3()),
                        EventWizardStep.valueOf(row.value4()), row.value5().toInstant(),
                        row.value6() == null ? null : new EventPoster(row.value6()), row.value7(),
                        toInstant(row.value8()), row.value9(), row.value10(),
                        new EventSalesTally(row.value11(), row.value12() + row.value15(), row.value13() + row.value16(),
                                row.value14() + row.value17())));
    }

    private static Instant toInstant(OffsetDateTime time) {
        return time == null ? null : time.toInstant();
    }

    /** 지우지도 취소하지도 않은 회차. */
    private static Condition openSession() {
        return EVENT_SESSION.EVENT_ID.eq(EVENT.ID).and(EVENT_SESSION.DELETED_AT.isNull()).and(EVENT_SESSION.CANCELLED_AT.isNull());
    }

    /** 배치도의 좌석을 회차마다 센 수. 꺼진 좌석과 구역에 배정하지 않은 좌석은 팔지 않는 칸이라 세지 않는다. */
    private static Field<Integer> seatCount(Condition status) {
        return DSL.field(DSL.selectCount()
                .from(EVENT_SESSION)
                .join(SEAT_STOCK).on(SEAT_STOCK.SESSION_ID.eq(EVENT_SESSION.ID))
                .join(EVENT_SEAT).on(EVENT_SEAT.ID.eq(SEAT_STOCK.SEAT_ID))
                .where(openSession())
                .and(EVENT_SEAT.ACTIVE)
                .and(EVENT_SEAT.ZONE_ID.isNotNull())
                .and(EVENT_SEAT.DELETED_AT.isNull())
                .and(status));
    }

    /** 좌석 번호가 없는 구역의 수를 회차마다 더한 값. */
    private static Field<Integer> quantitySum(Field<Integer> quantity) {
        return DSL.field(DSL.select(DSL.coalesce(DSL.sum(quantity), DSL.inline(0)).cast(Integer.class))
                .from(EVENT_SESSION)
                .join(QUANTITY_ZONE_STOCK).on(QUANTITY_ZONE_STOCK.SESSION_ID.eq(EVENT_SESSION.ID))
                .where(openSession()));
    }

    /** 그 행사의 지우지 않은 날짜를 모아 하나로 줄인 값 — 날짜가 없으면 NULL. */
    private static Field<LocalDate> scheduleDate(AggregateFunction<LocalDate> aggregate) {
        return DSL.field(DSL.select(aggregate)
                .from(EVENT_DATE)
                .where(EVENT_DATE.EVENT_ID.eq(EVENT.ID))
                .and(EVENT_DATE.DELETED_AT.isNull()));
    }
}
