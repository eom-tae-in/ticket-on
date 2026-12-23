package com.ticketon.persistence.inventory;

import static com.ticketon.persistence.jooq.Tables.AUDIENCE_ACCOUNT;
import static com.ticketon.persistence.jooq.Tables.EVENT_BLOCK;
import static com.ticketon.persistence.jooq.Tables.EVENT_DATE;
import static com.ticketon.persistence.jooq.Tables.EVENT_SCHEDULE;
import static com.ticketon.persistence.jooq.Tables.EVENT_SEAT;
import static com.ticketon.persistence.jooq.Tables.EVENT_SESSION;
import static com.ticketon.persistence.jooq.Tables.EVENT_ZONE;

import com.ticketon.domain.booking.BookingSelection;
import com.ticketon.domain.booking.SeatHold;
import com.ticketon.domain.event.Event;
import com.ticketon.domain.event.EventBasicInformation;
import com.ticketon.domain.event.EventCategoryCatalog;
import com.ticketon.domain.event.EventPublicAddress;
import com.ticketon.domain.event.EventTitle;
import com.ticketon.domain.event.EventType;
import com.ticketon.domain.event.Venue;
import com.ticketon.domain.organizer.OrganizerStatus;
import com.ticketon.persistence.booking.SeatHoldPersistenceAdapter;
import com.ticketon.persistence.event.EventPersistenceAdapter;
import com.ticketon.persistence.organizer.OrganizerRows;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import org.jooq.DSLContext;

/** 재고 표 테스트가 가리킬 줄 — 극단 새벽(docs/15 박정훈)의 연극, 3/14 · 3/15 저녁 회차, S석과 스탠딩A, 1층의 한 줄짜리 블록. 표에 바로 넣는다. */
public final class InventoryRows {

    private static final Instant CREATED_AT = Instant.parse("2026-02-01T01:00:00Z");

    private final DSLContext dsl;

    public InventoryRows(DSLContext dsl) {
        this.dsl = dsl;
    }

    /** 주최자 · 운영진 표를 비우고(행사와 재고도 함께 비워진다) 일정이 있는 연극 행사 하나를 넣는다. */
    public long freshPlay() {
        OrganizerRows rows = new OrganizerRows(dsl);
        rows.clear();
        long organizerId = rows.organizer("극단 새벽", OrganizerStatus.ACTIVE);
        EventBasicInformation information = new EventBasicInformation(EventTitle.of("새벽의 끝"), EventType.PERFORMANCE,
                EventCategoryCatalog.initial().select(EventType.PERFORMANCE, "연극", null), "극단 새벽의 신작입니다.",
                new Venue("새벽 소극장", "서울특별시 종로구 대학로 1"), null, null, null);
        long eventId = new EventPersistenceAdapter(dsl).add(Event.create(organizerId,
                new EventPublicAddress("aXb3kQ9-_mN2pL7vR4tY8wZ1aC5dE6fG"), information, CREATED_AT)).id().getAsLong();
        dsl.insertInto(EVENT_SCHEDULE)
                .set(EVENT_SCHEDULE.EVENT_ID, eventId)
                .set(EVENT_SCHEDULE.SESSION_MODE, "TIMED")
                .execute();
        return eventId;
    }

    /** 그 날짜 19시 회차 하나. */
    public long eveningSession(long eventId, LocalDate date) {
        long dateId = dsl.insertInto(EVENT_DATE)
                .set(EVENT_DATE.EVENT_ID, eventId)
                .set(EVENT_DATE.CALENDAR_DATE, date)
                .returningResult(EVENT_DATE.ID)
                .fetchSingle()
                .value1();
        return dsl.insertInto(EVENT_SESSION)
                .set(EVENT_SESSION.EVENT_ID, eventId)
                .set(EVENT_SESSION.DATE_ID, dateId)
                .set(EVENT_SESSION.START_TIME, LocalTime.of(19, 0))
                .set(EVENT_SESSION.PRICE_ADJUSTMENT_KIND, "NONE")
                .returningResult(EVENT_SESSION.ID)
                .fetchSingle()
                .value1();
    }

    public long designatedZone(long eventId, String name) {
        return zone(eventId, name, "DESIGNATED", null);
    }

    public long quantityZone(long eventId, String name, int capacity) {
        return zone(eventId, name, "QUANTITY", capacity);
    }

    /** 한 줄짜리 블록과 그 좌석 — 좌석 id를 번호 순으로 돌려준다. */
    public List<Long> seats(long eventId, long zoneId, String blockName, int count) {
        long blockId = dsl.insertInto(EVENT_BLOCK)
                .set(EVENT_BLOCK.EVENT_ID, eventId)
                .set(EVENT_BLOCK.NAME, blockName)
                .set(EVENT_BLOCK.ROW_COUNT, 1)
                .set(EVENT_BLOCK.COLUMN_COUNT, count)
                .set(EVENT_BLOCK.POSITION_X, 0)
                .set(EVENT_BLOCK.POSITION_Y, 0)
                .set(EVENT_BLOCK.ANGLE_DEGREES, 0)
                .returningResult(EVENT_BLOCK.ID)
                .fetchSingle()
                .value1();
        List<Long> seatIds = new ArrayList<>();
        for (int number = 1; number <= count; number++) {
            seatIds.add(dsl.insertInto(EVENT_SEAT)
                    .set(EVENT_SEAT.EVENT_ID, eventId)
                    .set(EVENT_SEAT.BLOCK_ID, blockId)
                    .set(EVENT_SEAT.SEAT_ROW, 1)
                    .set(EVENT_SEAT.SEAT_NUMBER, number)
                    .set(EVENT_SEAT.ZONE_ID, zoneId)
                    .set(EVENT_SEAT.ATTRIBUTE, "GENERAL")
                    .set(EVENT_SEAT.ACTIVE, true)
                    .returningResult(EVENT_SEAT.ID)
                    .fetchSingle()
                    .value1());
        }
        return seatIds;
    }

    /** 서로 다른 관객이 그 회차에 연 선점들 — 선점 id를 돌려준다. */
    public List<Long> holds(long eventId, long sessionId, int count) {
        List<Long> holdIds = new ArrayList<>();
        for (int index = 0; index < count; index++) {
            String email = "audience-" + eventId + "-" + index + "@example.com";
            long audienceId = dsl.insertInto(AUDIENCE_ACCOUNT)
                    .set(AUDIENCE_ACCOUNT.STATUS, "ACTIVE")
                    .set(AUDIENCE_ACCOUNT.NAME, "김서연")
                    .set(AUDIENCE_ACCOUNT.BIRTH_DATE, LocalDate.of(1999, 5, 1))
                    .set(AUDIENCE_ACCOUNT.EMAIL, email)
                    .set(AUDIENCE_ACCOUNT.EMAIL_LOWERCASE, email)
                    .set(AUDIENCE_ACCOUNT.PHONE_NUMBER, "010%05d%03d".formatted(eventId, index))
                    .set(AUDIENCE_ACCOUNT.PASSWORD_HASH, "{test}hashed-password")
                    .set(AUDIENCE_ACCOUNT.SIGNED_UP_AT, CREATED_AT.atOffset(ZoneOffset.UTC))
                    .set(AUDIENCE_ACCOUNT.EMAIL_VERIFIED_AT, CREATED_AT.atOffset(ZoneOffset.UTC))
                    .returningResult(AUDIENCE_ACCOUNT.ID)
                    .fetchSingle()
                    .value1();
            holdIds.add(new SeatHoldPersistenceAdapter(dsl).add(SeatHold.start(eventId, audienceId, BookingSelection.session(sessionId),
                    CREATED_AT)).id().getAsLong());
        }
        return holdIds;
    }

    private long zone(long eventId, String name, String kind, Integer capacity) {
        return dsl.insertInto(EVENT_ZONE)
                .set(EVENT_ZONE.EVENT_ID, eventId)
                .set(EVENT_ZONE.KIND, kind)
                .set(EVENT_ZONE.NAME, name)
                .set(EVENT_ZONE.COLOR, "#30A46C")
                .set(EVENT_ZONE.BASE_PRICE, 50_000L)
                .set(EVENT_ZONE.CAPACITY, capacity)
                .returningResult(EVENT_ZONE.ID)
                .fetchSingle()
                .value1();
    }
}
