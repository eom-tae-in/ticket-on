package com.ticketon.persistence.event;

import static com.ticketon.persistence.jooq.Tables.EVENT;
import static com.ticketon.persistence.jooq.Tables.EVENT_CATEGORY;
import static com.ticketon.persistence.jooq.Tables.EVENT_CHANGE_HISTORY;
import static com.ticketon.persistence.jooq.Tables.EVENT_DATE;
import static com.ticketon.persistence.jooq.Tables.EVENT_PAGE_TAKEDOWN;
import static com.ticketon.persistence.jooq.Tables.EVENT_SCHEDULE;
import static com.ticketon.persistence.jooq.Tables.EVENT_SESSION;
import static com.ticketon.persistence.jooq.Tables.ORGANIZER;

import com.ticketon.application.event.port.out.PublicEventListQueryPort;
import com.ticketon.application.event.query.PublicEventBadge;
import com.ticketon.application.event.query.PublicEventListCondition;
import com.ticketon.application.event.query.PublicEventPage;
import com.ticketon.application.event.query.PublicEventSort;
import com.ticketon.application.event.query.PublicEventSummary;
import com.ticketon.application.inventory.port.out.RemainingSeatsQueryPort;
import com.ticketon.application.inventory.query.ZoneRemainingSeats;
import com.ticketon.common.KoreanTime;
import com.ticketon.domain.event.EventCategorySelection;
import com.ticketon.domain.event.EventChangeHistoryTarget;
import com.ticketon.domain.event.EventPoster;
import com.ticketon.domain.event.EventStatus;
import com.ticketon.domain.event.EventType;
import com.ticketon.domain.event.EventVisibility;
import com.ticketon.domain.inventory.RemainingSeats;
import com.ticketon.domain.inventory.RemainingSeatsBadge;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.jooq.AggregateFunction;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.Record1;
import org.jooq.Select;
import org.jooq.SortField;
import org.jooq.impl.DSL;
import org.jooq.impl.SQLDataType;
import org.springframework.stereotype.Component;

/**
 * 공개 행사 목록 조회 어댑터. 조건에 맞는 한 쪽을 먼저 고르고, 그 행사들의 회차 잔여만 세어 배지를 정한다. 배지 규칙은 도메인
 * ({@link RemainingSeats#badge}, {@link RemainingSeatsBadge#forEventCard})을 쓴다.
 */
@Component
public class PublicEventListQueryPersistenceAdapter implements PublicEventListQueryPort {

    private static final List<String> LISTED_STATUSES = List.of(EventStatus.AWAITING_OPEN.name(), EventStatus.ON_SALE.name(),
            EventStatus.SALES_PAUSED.name());

    /**
     * 예매 종료의 기준 시각(한국 시각) — 회차형은 시작, 종일형은 마지막 입장(비웠으면 운영 종료). 날짜에 덮어쓴 운영 시간이 있으면 그것만 본다.
     * 도메인 {@code SessionTimes#bookingClosesAt}과 같은 규칙이다.
     */
    private static final Field<LocalTime> BOOKING_REFERENCE_TIME = DSL.coalesce(EVENT_SESSION.START_TIME, EVENT_DATE.OVERRIDE_LAST_ENTRY_TIME,
            EVENT_DATE.OVERRIDE_CLOSE_TIME, EVENT_SCHEDULE.DEFAULT_LAST_ENTRY_TIME, EVENT_SCHEDULE.DEFAULT_CLOSE_TIME);

    private final DSLContext dsl;
    private final RemainingSeatsQueryPort remainingSeatsQueryPort;

    public PublicEventListQueryPersistenceAdapter(DSLContext dsl, RemainingSeatsQueryPort remainingSeatsQueryPort) {
        this.dsl = dsl;
        this.remainingSeatsQueryPort = remainingSeatsQueryPort;
    }

    @Override
    public PublicEventPage find(PublicEventListCondition condition, Instant now, int offset, int limit) {
        Condition listed = listed(condition, now);
        Integer totalCount = dsl.selectCount().from(EVENT).join(ORGANIZER).on(ORGANIZER.ID.eq(EVENT.ORGANIZER_ID)).where(listed)
                .fetchSingle().value1();
        if (totalCount <= offset) {
            return new PublicEventPage(List.of(), totalCount);
        }
        Field<LocalDate> firstDate = sessionDate(DSL.min(EVENT_DATE.CALENDAR_DATE), DSL.noCondition()).as("first_date");
        Field<LocalDate> lastDate = sessionDate(DSL.max(EVENT_DATE.CALENDAR_DATE), DSL.noCondition()).as("last_date");
        var rows = dsl.select(EVENT.ID, EVENT.PUBLIC_ADDRESS, EVENT.TITLE, EVENT.EVENT_TYPE, EVENT.STATUS,
                        EVENT.POSTER_FILE_KEY, EVENT.VENUE_NAME, ORGANIZER.NAME, firstDate, lastDate)
                .from(EVENT)
                .join(ORGANIZER).on(ORGANIZER.ID.eq(EVENT.ORGANIZER_ID))
                .where(listed)
                .orderBy(order(condition.sort(), now), EVENT.ID.desc())
                .limit(limit)
                .offset(offset)
                .fetch();
        Map<Long, RemainingSeatsBadge> badges = badgesOf(rows.getValues(EVENT.ID), now);
        return new PublicEventPage(rows.stream()
                .map(row -> new PublicEventSummary(row.get(EVENT.PUBLIC_ADDRESS), row.get(EVENT.TITLE), EventType.valueOf(row.get(EVENT.EVENT_TYPE)),
                        row.get(EVENT.POSTER_FILE_KEY) == null ? null : new EventPoster(row.get(EVENT.POSTER_FILE_KEY)), row.get(firstDate),
                        row.get(lastDate), row.get(EVENT.VENUE_NAME), row.get(ORGANIZER.NAME),
                        badgeOf(EventStatus.valueOf(row.get(EVENT.STATUS)), badges.get(row.get(EVENT.ID)))))
                .toList(), totalCount);
    }

    private static Condition listed(PublicEventListCondition condition, Instant now) {
        Condition listed = EVENT.VISIBILITY.eq(EventVisibility.PUBLIC.name())
                .and(EVENT.STATUS.in(LISTED_STATUSES))
                .and(EVENT.DELETED_AT.isNull())
                .and(DSL.notExists(DSL.selectOne().from(EVENT_PAGE_TAKEDOWN)
                        .where(EVENT_PAGE_TAKEDOWN.EVENT_ID.eq(EVENT.ID)).and(EVENT_PAGE_TAKEDOWN.RESTORED_AT.isNull())))
                .and(DSL.exists(sessions(DSL.one(), bookable(now))));
        if (condition.type() != null) {
            listed = listed.and(EVENT.EVENT_TYPE.eq(condition.type().name()));
        }
        if (condition.categoryName() != null) {
            listed = listed.and(categoryIs(condition.categoryName()));
        }
        if (condition.keyword() != null) {
            listed = listed.and(EVENT.TITLE.containsIgnoreCase(condition.keyword()).or(ORGANIZER.NAME.containsIgnoreCase(condition.keyword())));
        }
        return listed;
    }

    private static Condition categoryIs(String categoryName) {
        if (categoryName.equals(EventCategorySelection.OTHER_CATEGORY_NAME)) {
            return EVENT.CATEGORY_ID.isNull();
        }
        return EVENT.CATEGORY_ID.in(DSL.select(EVENT_CATEGORY.ID).from(EVENT_CATEGORY).where(EVENT_CATEGORY.NAME.eq(categoryName)));
    }

    private static SortField<?> order(PublicEventSort sort, Instant now) {
        return switch (sort) {
            case SESSION_DATE -> sessionDate(DSL.min(EVENT_DATE.CALENDAR_DATE), bookable(now)).asc();
            // 판매를 시작하는 순간 제목의 첫 버전이 남는다(V26) — 그 시각이 등록 시각이다
            case NEWEST -> DSL.field(DSL.select(DSL.min(EVENT_CHANGE_HISTORY.VALID_FROM))
                    .from(EVENT_CHANGE_HISTORY)
                    .where(EVENT_CHANGE_HISTORY.EVENT_ID.eq(EVENT.ID))
                    .and(EVENT_CHANGE_HISTORY.TARGET.eq(EventChangeHistoryTarget.TITLE.name()))).desc().nullsLast();
        };
    }

    /** 취소하지도 지우지도 않은 그 행사의 회차. */
    private static <T> Select<Record1<T>> sessions(Field<T> field, Condition condition) {
        return DSL.select(field)
                .from(EVENT_SESSION)
                .join(EVENT_DATE).on(EVENT_DATE.ID.eq(EVENT_SESSION.DATE_ID))
                .join(EVENT_SCHEDULE).on(EVENT_SCHEDULE.EVENT_ID.eq(EVENT_SESSION.EVENT_ID))
                .where(EVENT_SESSION.EVENT_ID.eq(EVENT.ID))
                .and(EVENT_SESSION.CANCELLED_AT.isNull())
                .and(EVENT_SESSION.DELETED_AT.isNull())
                .and(condition);
    }

    private static Field<LocalDate> sessionDate(AggregateFunction<LocalDate> aggregate, Condition condition) {
        return DSL.field(sessions(aggregate, condition));
    }

    /** 예매 종료 시각이 아직 오지 않은 회차. */
    private static Condition bookable(Instant now) {
        Field<OffsetDateTime> closesAt = DSL.field("(({0} + {1}) at time zone {2}) - make_interval(mins => {3})", SQLDataType.TIMESTAMPWITHTIMEZONE,
                EVENT_DATE.CALENDAR_DATE, BOOKING_REFERENCE_TIME, DSL.inline(KoreanTime.ZONE.getId()), EVENT.BOOKING_CLOSE_LEAD_MINUTES);
        return closesAt.gt(now.atOffset(ZoneOffset.UTC));
    }

    /** 행사마다 아직 예매할 수 있는 회차의 표시를 모아 카드의 표시로 줄인다. */
    private Map<Long, RemainingSeatsBadge> badgesOf(Collection<Long> eventIds, Instant now) {
        Map<Long, Long> eventIdBySession = dsl.select(EVENT_SESSION.ID, EVENT_SESSION.EVENT_ID)
                .from(EVENT_SESSION)
                .join(EVENT).on(EVENT.ID.eq(EVENT_SESSION.EVENT_ID))
                .join(EVENT_DATE).on(EVENT_DATE.ID.eq(EVENT_SESSION.DATE_ID))
                .join(EVENT_SCHEDULE).on(EVENT_SCHEDULE.EVENT_ID.eq(EVENT_SESSION.EVENT_ID))
                .where(EVENT_SESSION.EVENT_ID.in(eventIds))
                .and(EVENT_SESSION.CANCELLED_AT.isNull())
                .and(EVENT_SESSION.DELETED_AT.isNull())
                .and(bookable(now))
                .fetchMap(EVENT_SESSION.ID, EVENT_SESSION.EVENT_ID);
        Map<Long, List<ZoneRemainingSeats>> zonesBySession = remainingSeatsQueryPort.remainingIn(eventIdBySession.keySet()).stream()
                .collect(Collectors.groupingBy(ZoneRemainingSeats::sessionId));
        return eventIdBySession.keySet().stream().collect(Collectors.groupingBy(eventIdBySession::get,
                Collectors.collectingAndThen(Collectors.mapping(
                        sessionId -> RemainingSeats.sum(zonesBySession.getOrDefault(sessionId, List.of()).stream().map(ZoneRemainingSeats::seats).toList())
                                .badge(), Collectors.toList()), RemainingSeatsBadge::forEventCard)));
    }

    private static PublicEventBadge badgeOf(EventStatus status, RemainingSeatsBadge remaining) {
        if (status == EventStatus.SALES_PAUSED) {
            return PublicEventBadge.SALES_PAUSED;
        }
        return switch (remaining) {
            case ALMOST_SOLD_OUT -> PublicEventBadge.ALMOST_SOLD_OUT;
            case SOLD_OUT -> PublicEventBadge.SOLD_OUT;
            case NONE -> null;
        };
    }
}
