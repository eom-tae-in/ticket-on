package com.ticketon.persistence.stats;

import static com.ticketon.persistence.jooq.Tables.BOOKING;
import static com.ticketon.persistence.jooq.Tables.PAYMENT_HISTORY_ENTRY;
import static com.ticketon.persistence.jooq.Tables.TICKET;
import static com.ticketon.persistence.jooq.Tables.TICKET_SESSION;
import static org.jooq.impl.DSL.count;
import static org.jooq.impl.DSL.sum;

import com.ticketon.application.stats.port.out.BookingStatusQueryPort;
import com.ticketon.application.stats.query.AgeGroupBookers;
import com.ticketon.application.stats.query.SalesAmount;
import com.ticketon.application.stats.query.ZoneTickets;
import com.ticketon.domain.booking.BookerAgeGroup;
import com.ticketon.domain.payment.PaymentHistoryEntryKind;
import com.ticketon.domain.ticket.TicketParentKind;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.Record2;
import org.jooq.Record3;
import org.jooq.Table;
import org.springframework.stereotype.Component;

/** 예매 현황 조회 어댑터. */
@Component
public class BookingStatusQueryPersistenceAdapter implements BookingStatusQueryPort {

    private static final Condition LIVE_TICKET = TICKET.CANCELLED_AT.isNull();
    private static final Condition BOOKED = TICKET.PARENT_KIND.eq(TicketParentKind.BOOKING.name());

    private final DSLContext dsl;

    public BookingStatusQueryPersistenceAdapter(DSLContext dsl) {
        this.dsl = dsl;
    }

    @Override
    public List<ZoneTickets> countTickets(long eventId, Instant todayStartsAt) {
        Condition paidToday = BOOKING.PAID_AT.ge(todayStartsAt.atOffset(ZoneOffset.UTC));
        return dsl.select(TICKET_SESSION.SESSION_ID, TICKET.ZONE_ID, count().filterWhere(BOOKED),
                        count().filterWhere(BOOKED.and(paidToday)),
                        count().filterWhere(TICKET.PARENT_KIND.eq(TicketParentKind.INVITATION.name())))
                .from(TICKET_SESSION)
                .join(TICKET).on(TICKET.ID.eq(TICKET_SESSION.TICKET_ID))
                .leftJoin(BOOKING).on(BOOKING.ID.eq(TICKET.PARENT_ID).and(BOOKED))
                .where(TICKET.EVENT_ID.eq(eventId))
                .and(LIVE_TICKET)
                .and(TICKET_SESSION.FORFEITED_AT.isNull())
                .groupBy(TICKET_SESSION.SESSION_ID, TICKET.ZONE_ID)
                .fetch(row -> new ZoneTickets(row.value1(), row.value2(), row.value3(), row.value4(), row.value5()));
    }

    @Override
    public SalesAmount salesAmountOf(long eventId) {
        Map<String, BigDecimal> amounts = dsl.select(PAYMENT_HISTORY_ENTRY.KIND, sum(PAYMENT_HISTORY_ENTRY.AMOUNT))
                .from(PAYMENT_HISTORY_ENTRY)
                .join(BOOKING).on(BOOKING.ID.eq(PAYMENT_HISTORY_ENTRY.BOOKING_ID))
                .where(BOOKING.EVENT_ID.eq(eventId))
                .groupBy(PAYMENT_HISTORY_ENTRY.KIND)
                .fetchMap(PAYMENT_HISTORY_ENTRY.KIND, sum(PAYMENT_HISTORY_ENTRY.AMOUNT));
        return new SalesAmount(amounts.getOrDefault(PaymentHistoryEntryKind.PAYMENT.name(), BigDecimal.ZERO).longValueExact(),
                amounts.getOrDefault(PaymentHistoryEntryKind.REFUND.name(), BigDecimal.ZERO).longValueExact());
    }

    @Override
    public List<AgeGroupBookers> countBookersByAgeGroup(long eventId) {
        Table<Record2<Long, String>> bookers = dsl.select(BOOKING.AUDIENCE_ACCOUNT_ID, BOOKING.AGE_GROUP)
                .distinctOn(BOOKING.AUDIENCE_ACCOUNT_ID)
                .from(TICKET)
                .join(BOOKING).on(BOOKING.ID.eq(TICKET.PARENT_ID))
                .where(TICKET.EVENT_ID.eq(eventId))
                .and(BOOKED)
                .and(LIVE_TICKET)
                .orderBy(BOOKING.AUDIENCE_ACCOUNT_ID, BOOKING.ID.desc())
                .asTable("event_booker");
        Field<String> ageGroup = bookers.field(BOOKING.AGE_GROUP);
        List<AgeGroupBookers> counts = new ArrayList<>(dsl.select(ageGroup, count())
                .from(bookers)
                .groupBy(ageGroup)
                .fetch(row -> new AgeGroupBookers(null, BookerAgeGroup.valueOf(row.value1()), row.value2())));
        counts.addAll(countSessionBookers(eventId));
        return counts;
    }

    private List<AgeGroupBookers> countSessionBookers(long eventId) {
        Table<Record3<Long, Long, String>> bookers = dsl
                .select(TICKET_SESSION.SESSION_ID, BOOKING.AUDIENCE_ACCOUNT_ID, BOOKING.AGE_GROUP)
                .distinctOn(TICKET_SESSION.SESSION_ID, BOOKING.AUDIENCE_ACCOUNT_ID)
                .from(TICKET_SESSION)
                .join(TICKET).on(TICKET.ID.eq(TICKET_SESSION.TICKET_ID))
                .join(BOOKING).on(BOOKING.ID.eq(TICKET.PARENT_ID))
                .where(TICKET.EVENT_ID.eq(eventId))
                .and(BOOKED)
                .and(LIVE_TICKET)
                .and(TICKET_SESSION.FORFEITED_AT.isNull())
                .orderBy(TICKET_SESSION.SESSION_ID, BOOKING.AUDIENCE_ACCOUNT_ID, BOOKING.ID.desc())
                .asTable("session_booker");
        Field<Long> sessionId = bookers.field(TICKET_SESSION.SESSION_ID);
        Field<String> ageGroup = bookers.field(BOOKING.AGE_GROUP);
        return dsl.select(sessionId, ageGroup, count())
                .from(bookers)
                .groupBy(sessionId, ageGroup)
                .fetch(row -> new AgeGroupBookers(row.value1(), BookerAgeGroup.valueOf(row.value2()), row.value3()));
    }
}
