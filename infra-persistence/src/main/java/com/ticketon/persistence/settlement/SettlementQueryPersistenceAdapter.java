package com.ticketon.persistence.settlement;

import static com.ticketon.persistence.jooq.Tables.BOOKING;
import static com.ticketon.persistence.jooq.Tables.EVENT;
import static com.ticketon.persistence.jooq.Tables.EVENT_DATE;
import static com.ticketon.persistence.jooq.Tables.EVENT_SESSION;
import static com.ticketon.persistence.jooq.Tables.EVENT_ZONE;
import static com.ticketon.persistence.jooq.Tables.ORGANIZER;
import static com.ticketon.persistence.jooq.Tables.ORGANIZER_CANCELLATION;
import static com.ticketon.persistence.jooq.Tables.PAYMENT_HISTORY_ENTRY;
import static com.ticketon.persistence.jooq.Tables.PAYMENT_HISTORY_ENTRY_TICKET;
import static com.ticketon.persistence.jooq.Tables.TICKET;
import static com.ticketon.persistence.jooq.Tables.TICKET_SESSION;
import static org.jooq.impl.DSL.coalesce;
import static org.jooq.impl.DSL.count;
import static org.jooq.impl.DSL.exists;
import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.inline;
import static org.jooq.impl.DSL.max;
import static org.jooq.impl.DSL.name;
import static org.jooq.impl.DSL.select;
import static org.jooq.impl.DSL.selectCount;
import static org.jooq.impl.DSL.selectOne;
import static org.jooq.impl.DSL.sum;
import static org.jooq.impl.DSL.when;

import com.ticketon.application.settlement.port.out.SettlementQueryPort;
import com.ticketon.application.settlement.query.ClosedEvent;
import com.ticketon.application.settlement.query.SettlementDeduction;
import com.ticketon.application.settlement.query.SettlementDeduction.Cause;
import com.ticketon.application.settlement.query.SettlementTotals;
import com.ticketon.application.settlement.query.ZoneSales;
import com.ticketon.common.KoreanTime;
import com.ticketon.domain.event.EventStatus;
import com.ticketon.domain.eventchange.CompensationDecision;
import com.ticketon.domain.organizer.OrganizerStatus;
import com.ticketon.domain.payment.PaymentHistoryEntryKind;
import com.ticketon.domain.ticket.TicketCancellationReason;
import com.ticketon.domain.ticket.TicketParentKind;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.Record1;
import org.jooq.Record5;
import org.jooq.Select;
import org.jooq.Table;
import org.jooq.impl.SQLDataType;
import org.springframework.stereotype.Component;

/** 정산 화면 조회 어댑터. 금액은 모두 결제 내역(payment_history_entry — V37)에서 더한다. */
@Component
public class SettlementQueryPersistenceAdapter implements SettlementQueryPort {

    private static final Condition BOOKED = TICKET.PARENT_KIND.eq(TicketParentKind.BOOKING.name());

    private final DSLContext dsl;

    public SettlementQueryPersistenceAdapter(DSLContext dsl) {
        this.dsl = dsl;
    }

    @Override
    public SettlementTotals totalsOf(long eventId) {
        return dsl.select(amountOf(PaymentHistoryEntryKind.PAYMENT), amountOf(PaymentHistoryEntryKind.REFUND),
                        amountOf(PaymentHistoryEntryKind.COMPENSATION), amountOf(PaymentHistoryEntryKind.DELAY_REFUND),
                        ticketCount(BOOKED),
                        ticketCount(TICKET.PARENT_KIND.eq(TicketParentKind.INVITATION.name()).and(TICKET.CANCELLED_AT.isNull())))
                .from(EVENT)
                .where(EVENT.ID.eq(eventId))
                .fetchSingle(row -> new SettlementTotals(row.value1().longValueExact(), row.value2().longValueExact(),
                        row.value3().longValueExact(), row.value4().longValueExact(), row.value5(), row.value6()));
    }

    private static Field<BigDecimal> amountOf(PaymentHistoryEntryKind kind) {
        return coalesce(field(select(sum(PAYMENT_HISTORY_ENTRY.AMOUNT))
                .from(PAYMENT_HISTORY_ENTRY)
                .join(BOOKING).on(BOOKING.ID.eq(PAYMENT_HISTORY_ENTRY.BOOKING_ID))
                .where(BOOKING.EVENT_ID.eq(EVENT.ID))
                .and(PAYMENT_HISTORY_ENTRY.KIND.eq(kind.name()))), BigDecimal.ZERO);
    }

    private static Field<Integer> ticketCount(Condition counted) {
        return field(selectCount().from(TICKET).where(TICKET.EVENT_ID.eq(EVENT.ID)).and(counted));
    }

    /** 줄마다의 까닭을 정한 뒤 까닭끼리 모은다. 배상 줄은 많아야 예매 건 수의 몇 배다. */
    @Override
    public List<SettlementDeduction> deductionsOf(long eventId) {
        Field<LocalDate[]> dates = field("array_agg(distinct {0})", SQLDataType.LOCALDATE.array(), EVENT_DATE.CALENDAR_DATE);
        Field<Long[]> tickets = field("array_agg(distinct {0})", SQLDataType.BIGINT.array(), PAYMENT_HISTORY_ENTRY_TICKET.TICKET_ID);
        // 묶음권의 그날 몫 — 그 회차가 취소돼 나갔는지, 출연자가 바뀌어 관객이 그날을 포기했는지는 회차에서 본다.
        var entrySession = EVENT_SESSION.as("entry_session");
        Field<String> cause = when(PAYMENT_HISTORY_ENTRY.KIND.eq(PaymentHistoryEntryKind.DELAY_REFUND.name()),
                        inline(Cause.PERFORMANCE_DELAY.name()))
                .when(PAYMENT_HISTORY_ENTRY.CANCELLATION_REASON.eq(TicketCancellationReason.EVENT_CANCELLED.name()),
                        inline(Cause.EVENT_CANCELLED.name()))
                .when(PAYMENT_HISTORY_ENTRY.CANCELLATION_REASON.eq(TicketCancellationReason.PERFORMANCE_STOPPED.name())
                        .or(entrySession.STOPPED_AT.isNotNull()), inline(Cause.PERFORMANCE_STOPPED.name()))
                .when(PAYMENT_HISTORY_ENTRY.CANCELLATION_REASON.eq(TicketCancellationReason.SESSION_CANCELLED.name())
                        .or(entrySession.CANCELLED_AT.le(PAYMENT_HISTORY_ENTRY.OCCURRED_AT)), inline(Cause.SESSION_CANCELLED.name()))
                .otherwise(inline(Cause.PERFORMER_CHANGE.name()));
        Map<Cause, List<Record5<Long, String, Long, LocalDate[], Long[]>>> entries = dsl
                .select(PAYMENT_HISTORY_ENTRY.ID, cause, PAYMENT_HISTORY_ENTRY.AMOUNT, dates, tickets)
                .from(PAYMENT_HISTORY_ENTRY)
                .join(BOOKING).on(BOOKING.ID.eq(PAYMENT_HISTORY_ENTRY.BOOKING_ID))
                .leftJoin(entrySession).on(entrySession.ID.eq(PAYMENT_HISTORY_ENTRY.SESSION_ID))
                .join(PAYMENT_HISTORY_ENTRY_TICKET).on(PAYMENT_HISTORY_ENTRY_TICKET.ENTRY_ID.eq(PAYMENT_HISTORY_ENTRY.ID))
                .join(TICKET_SESSION).on(TICKET_SESSION.TICKET_ID.eq(PAYMENT_HISTORY_ENTRY_TICKET.TICKET_ID))
                        .and(PAYMENT_HISTORY_ENTRY.SESSION_ID.isNull().or(TICKET_SESSION.SESSION_ID.eq(PAYMENT_HISTORY_ENTRY.SESSION_ID)))
                .join(EVENT_SESSION).on(EVENT_SESSION.ID.eq(TICKET_SESSION.SESSION_ID))
                .join(EVENT_DATE).on(EVENT_DATE.ID.eq(EVENT_SESSION.DATE_ID))
                .where(BOOKING.EVENT_ID.eq(eventId))
                .and(PAYMENT_HISTORY_ENTRY.KIND.in(PaymentHistoryEntryKind.COMPENSATION.name(), PaymentHistoryEntryKind.DELAY_REFUND.name()))
                .groupBy(PAYMENT_HISTORY_ENTRY.ID, entrySession.ID)
                .fetch()
                .stream()
                .collect(Collectors.groupingBy(row -> Cause.valueOf(row.value2())));
        return entries.entrySet().stream().sorted(Comparator.comparing(Map.Entry::getKey))
                .map(grouped -> toDeduction(grouped.getKey(), grouped.getValue())).toList();
    }

    private static SettlementDeduction toDeduction(Cause cause, List<Record5<Long, String, Long, LocalDate[], Long[]>> entries) {
        Set<LocalDate> dates = new TreeSet<>();
        Set<Long> tickets = new HashSet<>();
        entries.forEach(entry -> {
            dates.addAll(Arrays.asList(entry.value4()));
            tickets.addAll(Arrays.asList(entry.value5()));
        });
        return new SettlementDeduction(cause, List.copyOf(dates), tickets.size(), entries.stream().mapToLong(Record5::value3).sum());
    }

    /** 묶음권의 그날 몫은 도메인(BundleDayPrices)과 같이 원 미만을 버린다. */
    @Override
    public List<ZoneSales> salesOf(long eventId) {
        Field<Long> paid = TICKET.BASE_PRICE.minus(TICKET.DISCOUNT_AMOUNT).as("paid");
        Field<Long> dayShare = TICKET.BASE_PRICE.minus(TICKET.DISCOUNT_AMOUNT).times(TICKET_SESSION.PURCHASED_PRICE)
                .div(sum(TICKET_SESSION.PURCHASED_PRICE).over().partitionBy(TICKET.ID).cast(SQLDataType.BIGINT)).as("day_share");
        Table<?> shares = select(TICKET.ID, TICKET.ZONE_ID, TICKET_SESSION.SESSION_ID, TICKET_SESSION.POSITION, paid, dayShare)
                .from(TICKET)
                .join(TICKET_SESSION).on(TICKET_SESSION.TICKET_ID.eq(TICKET.ID))
                .where(TICKET.EVENT_ID.eq(eventId)).and(BOOKED)
                .asTable("shares");
        Field<Long> ticketId = shares.field(TICKET.ID);
        Field<Long> shareOf = shares.field(dayShare);
        Field<BigDecimal> leftover = shares.field(paid).minus(sum(shareOf).over().partitionBy(ticketId)).cast(SQLDataType.NUMERIC);
        Table<?> filled = select(shares.field(TICKET.ZONE_ID), shares.field(TICKET_SESSION.SESSION_ID),
                shareOf.cast(SQLDataType.NUMERIC).plus(when(shares.field(TICKET_SESSION.POSITION).eq(1), leftover).otherwise(BigDecimal.ZERO))
                        .as("amount"))
                .from(shares).asTable("filled");
        Field<BigDecimal> amount = filled.field(name("amount"), BigDecimal.class);
        return dsl.select(EVENT_SESSION.ID, EVENT_DATE.CALENDAR_DATE, EVENT_SESSION.START_TIME, EVENT_SESSION.CANCELLED_AT, EVENT_ZONE.ID,
                        EVENT_ZONE.NAME, count(), sum(amount))
                .from(filled)
                .join(EVENT_SESSION).on(EVENT_SESSION.ID.eq(filled.field(TICKET_SESSION.SESSION_ID)))
                .join(EVENT_DATE).on(EVENT_DATE.ID.eq(EVENT_SESSION.DATE_ID))
                .join(EVENT_ZONE).on(EVENT_ZONE.ID.eq(filled.field(TICKET.ZONE_ID)))
                .groupBy(EVENT_SESSION.ID, EVENT_DATE.ID, EVENT_ZONE.ID)
                .orderBy(EVENT_DATE.CALENDAR_DATE, EVENT_SESSION.START_TIME, EVENT_SESSION.ID, EVENT_ZONE.ID)
                .fetch(row -> new ZoneSales(row.value1(), row.value2(), row.value3(), row.value4() != null, row.value5(), row.value6(),
                        row.value7(), row.value8().longValueExact()));
    }

    @Override
    public List<ClosedEvent> findUnsettled() {
        return closedEvents(EVENT.STATUS.in(EventStatus.ENDED.name(), EventStatus.CANCELLED.name()));
    }

    @Override
    public Optional<ClosedEvent> findClosed(long eventId) {
        return closedEvents(EVENT.STATUS.in(EventStatus.ENDED.name(), EventStatus.CANCELLED.name(), EventStatus.SETTLED.name())
                .and(EVENT.ID.eq(eventId))).stream().findFirst();
    }

    private List<ClosedEvent> closedEvents(Condition closed) {
        Select<Record1<OffsetDateTime>> lastCancelled = select(max(ORGANIZER_CANCELLATION.OCCURRED_AT)).from(ORGANIZER_CANCELLATION)
                .where(ORGANIZER_CANCELLATION.EVENT_ID.eq(EVENT.ID));
        Field<OffsetDateTime> endedAt = coalesce(EVENT.ENDED_AT, field(lastCancelled), EVENT.LAST_MODIFIED_AT);
        Field<Boolean> undecided = field(exists(selectOne().from(ORGANIZER_CANCELLATION)
                .where(ORGANIZER_CANCELLATION.EVENT_ID.eq(EVENT.ID))
                .and(ORGANIZER_CANCELLATION.COMPENSATION_DECISION.eq(CompensationDecision.AWAITING.name()))));
        return dsl.select(EVENT.ID, EVENT.TITLE, ORGANIZER.ID, ORGANIZER.NAME, endedAt, EVENT.ENDED_AT, undecided, ORGANIZER.STATUS)
                .from(EVENT)
                .join(ORGANIZER).on(ORGANIZER.ID.eq(EVENT.ORGANIZER_ID))
                .where(closed)
                .and(EVENT.DELETED_AT.isNull())
                .orderBy(endedAt, EVENT.ID)
                .fetch(row -> new ClosedEvent(row.value1(), row.value2(), row.value3(), row.value4(),
                        KoreanTime.toDate(row.value5().toInstant()), row.value6() == null, row.value7(),
                        OrganizerStatus.PERMANENTLY_SUSPENDED.name().equals(row.value8()), totalsOf(row.value1())));
    }
}
