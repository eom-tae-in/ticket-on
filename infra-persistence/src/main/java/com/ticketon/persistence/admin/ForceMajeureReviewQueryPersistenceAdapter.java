package com.ticketon.persistence.admin;

import static com.ticketon.persistence.jooq.Tables.BOOKING;
import static com.ticketon.persistence.jooq.Tables.EVENT;
import static com.ticketon.persistence.jooq.Tables.EVENT_DATE;
import static com.ticketon.persistence.jooq.Tables.EVENT_SESSION;
import static com.ticketon.persistence.jooq.Tables.HELD_COMPENSATION;
import static com.ticketon.persistence.jooq.Tables.ORGANIZER;
import static com.ticketon.persistence.jooq.Tables.ORGANIZER_CANCELLATION;
import static com.ticketon.persistence.jooq.Tables.ORGANIZER_CANCELLATION_SESSION;
import static com.ticketon.persistence.jooq.Tables.PAYMENT_HISTORY_ENTRY;
import static com.ticketon.persistence.jooq.Tables.PAYMENT_REFUND;
import static org.jooq.impl.DSL.coalesce;
import static org.jooq.impl.DSL.countDistinct;
import static org.jooq.impl.DSL.exists;
import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.select;
import static org.jooq.impl.DSL.selectOne;
import static org.jooq.impl.DSL.sum;

import com.ticketon.application.admin.port.out.ForceMajeureReviewQueryPort;
import com.ticketon.application.admin.query.ForceMajeureReview;
import com.ticketon.application.admin.query.ForceMajeureReview.ReviewedSession;
import com.ticketon.domain.eventchange.CompensationDecision;
import com.ticketon.domain.payment.PaymentHistoryEntryKind;
import com.ticketon.domain.ticket.TicketCancellationReason;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.Record1;
import org.jooq.Select;
import org.springframework.stereotype.Component;

/**
 * 불가항력 확인 화면 조회 어댑터(organizer_cancellation · held_compensation — V48). 환불은 취소와 같은 시각에 남긴 내역의 환불 줄이다 — 취소 처리는 내역과
 * 이력에 같은 시각을 적는다.
 */
@Component
public class ForceMajeureReviewQueryPersistenceAdapter implements ForceMajeureReviewQueryPort {

    private static final Select<Record1<Long>> HELD_BOOKINGS = select(HELD_COMPENSATION.BOOKING_ID).from(HELD_COMPENSATION)
            .where(HELD_COMPENSATION.CANCELLATION_ID.eq(ORGANIZER_CANCELLATION.ID));

    private final DSLContext dsl;

    public ForceMajeureReviewQueryPersistenceAdapter(DSLContext dsl) {
        this.dsl = dsl;
    }

    @Override
    public Optional<ForceMajeureReview> find(long cancellationId) {
        Field<Integer> bookers = field(select(countDistinct(BOOKING.AUDIENCE_ACCOUNT_ID)).from(BOOKING).where(BOOKING.ID.in(HELD_BOOKINGS)));
        Field<BigDecimal> refunded = field(select(coalesce(sum(PAYMENT_HISTORY_ENTRY.AMOUNT), BigDecimal.ZERO)).from(PAYMENT_HISTORY_ENTRY)
                .where(PAYMENT_HISTORY_ENTRY.KIND.eq(PaymentHistoryEntryKind.REFUND.name()))
                .and(PAYMENT_HISTORY_ENTRY.OCCURRED_AT.eq(ORGANIZER_CANCELLATION.OCCURRED_AT))
                .and(PAYMENT_HISTORY_ENTRY.BOOKING_ID.in(HELD_BOOKINGS)));
        Field<Boolean> refundsOpen = field(exists(selectOne().from(PAYMENT_REFUND)
                .where(PAYMENT_REFUND.REQUESTED_AT.eq(ORGANIZER_CANCELLATION.OCCURRED_AT))
                .and(PAYMENT_REFUND.COMPLETED_AT.isNull())
                .and(PAYMENT_REFUND.BOOKING_ID.in(HELD_BOOKINGS))));
        Field<BigDecimal> held = field(select(sum(HELD_COMPENSATION.AMOUNT)).from(HELD_COMPENSATION)
                .where(HELD_COMPENSATION.CANCELLATION_ID.eq(ORGANIZER_CANCELLATION.ID)));
        return dsl.select(ORGANIZER_CANCELLATION, ORGANIZER.NAME, EVENT.TITLE, bookers, refunded, refundsOpen, held)
                .from(ORGANIZER_CANCELLATION)
                .join(EVENT).on(EVENT.ID.eq(ORGANIZER_CANCELLATION.EVENT_ID))
                .join(ORGANIZER).on(ORGANIZER.ID.eq(EVENT.ORGANIZER_ID))
                .where(ORGANIZER_CANCELLATION.ID.eq(cancellationId))
                .and(ORGANIZER_CANCELLATION.COMPENSATION_DECISION.ne(CompensationDecision.NOTHING_HELD.name()))
                .fetchOptional(row -> new ForceMajeureReview(cancellationId, row.value2(), row.value3(),
                        TicketCancellationReason.valueOf(row.value1().getReason()), sessionsOf(cancellationId), row.value1().getExplanation(),
                        row.value1().getOccurredAt().toInstant(), row.value4(), row.value5().longValueExact(), row.value6(),
                        row.value7().longValueExact(), CompensationDecision.valueOf(row.value1().getCompensationDecision()),
                        toInstant(row.value1().getDecidedAt())));
    }

    private List<ReviewedSession> sessionsOf(long cancellationId) {
        return dsl.select(EVENT_DATE.CALENDAR_DATE, EVENT_SESSION.START_TIME)
                .from(ORGANIZER_CANCELLATION_SESSION)
                .join(EVENT_SESSION).on(EVENT_SESSION.ID.eq(ORGANIZER_CANCELLATION_SESSION.SESSION_ID))
                .join(EVENT_DATE).on(EVENT_DATE.ID.eq(EVENT_SESSION.DATE_ID))
                .where(ORGANIZER_CANCELLATION_SESSION.CANCELLATION_ID.eq(cancellationId))
                .orderBy(EVENT_DATE.CALENDAR_DATE, EVENT_SESSION.START_TIME)
                .fetch(row -> new ReviewedSession(row.value1(), row.value2()));
    }

    private static Instant toInstant(OffsetDateTime time) {
        return time == null ? null : time.toInstant();
    }
}
