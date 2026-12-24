package com.ticketon.persistence.eventchange;

import static com.ticketon.persistence.jooq.Tables.HELD_COMPENSATION;
import static com.ticketon.persistence.jooq.Tables.HELD_COMPENSATION_TICKET;
import static com.ticketon.persistence.jooq.Tables.ORGANIZER_CANCELLATION;
import static com.ticketon.persistence.jooq.Tables.ORGANIZER_CANCELLATION_SESSION;

import com.ticketon.application.eventchange.port.out.OrganizerCancellationRepository;
import com.ticketon.domain.eventchange.CancellationCause;
import com.ticketon.domain.eventchange.CancellationInitiator;
import com.ticketon.domain.eventchange.CompensationDecision;
import com.ticketon.domain.eventchange.ForceMajeureExplanation;
import com.ticketon.domain.eventchange.HeldCompensation;
import com.ticketon.domain.eventchange.OrganizerCancellation;
import com.ticketon.domain.eventchange.TicketCompensation;
import com.ticketon.domain.payment.PaymentHistoryCause;
import com.ticketon.domain.payment.PaymentHistoryCause.BundleDayShare;
import com.ticketon.domain.pricing.Money;
import com.ticketon.domain.ticket.TicketCancellationReason;
import com.ticketon.persistence.jooq.tables.records.OrganizerCancellationRecord;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.jooq.DSLContext;
import org.springframework.stereotype.Component;

/** 주최자 취소 이력과 보류한 배상의 저장소(organizer_cancellation · held_compensation — V48) 어댑터. */
@Component
public class OrganizerCancellationPersistenceAdapter implements OrganizerCancellationRepository {

    private final DSLContext dsl;

    public OrganizerCancellationPersistenceAdapter(DSLContext dsl) {
        this.dsl = dsl;
    }

    @Override
    public OrganizerCancellation add(OrganizerCancellation added) {
        if (added.id().isPresent()) {
            throw new IllegalArgumentException("이미 저장된 취소 이력입니다: " + added.id().getAsLong());
        }
        long cancellationId = dsl.insertInto(ORGANIZER_CANCELLATION)
                .set(ORGANIZER_CANCELLATION.EVENT_ID, added.eventId())
                .set(ORGANIZER_CANCELLATION.REASON, added.reason().name())
                .set(ORGANIZER_CANCELLATION.CAUSE, added.cause().name())
                .set(ORGANIZER_CANCELLATION.INITIATOR, added.initiator().name())
                .set(ORGANIZER_CANCELLATION.EXPLANATION, added.explanation().map(ForceMajeureExplanation::value).orElse(null))
                .set(ORGANIZER_CANCELLATION.OCCURRED_AT, toDatabaseTime(added.occurredAt()))
                .set(ORGANIZER_CANCELLATION.COMPENSATION_DECISION, added.decision().name())
                .returningResult(ORGANIZER_CANCELLATION.ID)
                .fetchSingle()
                .value1();
        for (long sessionId : added.sessionIds()) {
            dsl.insertInto(ORGANIZER_CANCELLATION_SESSION)
                    .set(ORGANIZER_CANCELLATION_SESSION.CANCELLATION_ID, cancellationId)
                    .set(ORGANIZER_CANCELLATION_SESSION.SESSION_ID, sessionId)
                    .set(ORGANIZER_CANCELLATION_SESSION.EVENT_ID, added.eventId())
                    .execute();
        }
        added.heldCompensations().forEach(held -> addHeld(cancellationId, held));
        return findById(cancellationId).orElseThrow();
    }

    private void addHeld(long cancellationId, HeldCompensation held) {
        long compensationId = dsl.insertInto(HELD_COMPENSATION)
                .set(HELD_COMPENSATION.CANCELLATION_ID, cancellationId)
                .set(HELD_COMPENSATION.BOOKING_ID, held.bookingId())
                .set(HELD_COMPENSATION.SESSION_ID, held.compensation().refundCause() instanceof BundleDayShare(long sessionId) ? sessionId : null)
                .set(HELD_COMPENSATION.AMOUNT, held.amount().won())
                .returningResult(HELD_COMPENSATION.ID)
                .fetchSingle()
                .value1();
        List<Long> ticketIds = held.compensation().ticketIds();
        for (int index = 0; index < ticketIds.size(); index++) {
            dsl.insertInto(HELD_COMPENSATION_TICKET)
                    .set(HELD_COMPENSATION_TICKET.COMPENSATION_ID, compensationId)
                    .set(HELD_COMPENSATION_TICKET.POSITION, index + 1)
                    .set(HELD_COMPENSATION_TICKET.TICKET_ID, ticketIds.get(index))
                    .execute();
        }
    }

    @Override
    public Optional<OrganizerCancellation> findById(long cancellationId) {
        return dsl.selectFrom(ORGANIZER_CANCELLATION).where(ORGANIZER_CANCELLATION.ID.eq(cancellationId)).fetchOptional().map(this::toCancellation);
    }

    @Override
    public Optional<OrganizerCancellation> findByIdForUpdate(long cancellationId) {
        return dsl.selectFrom(ORGANIZER_CANCELLATION).where(ORGANIZER_CANCELLATION.ID.eq(cancellationId)).forUpdate().fetchOptional()
                .map(this::toCancellation);
    }

    @Override
    public void updateDecision(OrganizerCancellation decided) {
        dsl.update(ORGANIZER_CANCELLATION)
                .set(ORGANIZER_CANCELLATION.COMPENSATION_DECISION, decided.decision().name())
                .set(ORGANIZER_CANCELLATION.DECIDED_AT, toDatabaseTime(decided.decidedAt().orElseThrow()))
                .where(ORGANIZER_CANCELLATION.ID.eq(decided.id().orElseThrow()))
                .execute();
    }

    @Override
    public List<OrganizerCancellation> findByEventId(long eventId) {
        return dsl.selectFrom(ORGANIZER_CANCELLATION).where(ORGANIZER_CANCELLATION.EVENT_ID.eq(eventId)).orderBy(ORGANIZER_CANCELLATION.ID)
                .fetch().map(this::toCancellation);
    }

    @Override
    public boolean existsAwaitingDecision(long eventId) {
        return dsl.fetchExists(ORGANIZER_CANCELLATION, ORGANIZER_CANCELLATION.EVENT_ID.eq(eventId)
                .and(ORGANIZER_CANCELLATION.COMPENSATION_DECISION.eq(CompensationDecision.AWAITING.name())));
    }

    private OrganizerCancellation toCancellation(OrganizerCancellationRecord row) {
        TicketCancellationReason reason = TicketCancellationReason.valueOf(row.getReason());
        List<Long> sessionIds = dsl.select(ORGANIZER_CANCELLATION_SESSION.SESSION_ID).from(ORGANIZER_CANCELLATION_SESSION)
                .where(ORGANIZER_CANCELLATION_SESSION.CANCELLATION_ID.eq(row.getId())).orderBy(ORGANIZER_CANCELLATION_SESSION.SESSION_ID)
                .fetch(ORGANIZER_CANCELLATION_SESSION.SESSION_ID);
        return OrganizerCancellation.restore(row.getId(), row.getEventId(), sessionIds, reason, CancellationCause.valueOf(row.getCause()),
                CancellationInitiator.valueOf(row.getInitiator()), ForceMajeureExplanation.fromInput(row.getExplanation()).orElse(null),
                row.getOccurredAt().toInstant(), heldOf(row.getId(), reason), CompensationDecision.valueOf(row.getCompensationDecision()),
                row.getDecidedAt() == null ? null : row.getDecidedAt().toInstant());
    }

    private List<HeldCompensation> heldOf(long cancellationId, TicketCancellationReason reason) {
        Map<Long, List<Long>> ticketIds = dsl.select(HELD_COMPENSATION_TICKET.COMPENSATION_ID, HELD_COMPENSATION_TICKET.TICKET_ID)
                .from(HELD_COMPENSATION_TICKET)
                .join(HELD_COMPENSATION).on(HELD_COMPENSATION.ID.eq(HELD_COMPENSATION_TICKET.COMPENSATION_ID))
                .where(HELD_COMPENSATION.CANCELLATION_ID.eq(cancellationId))
                .orderBy(HELD_COMPENSATION_TICKET.COMPENSATION_ID, HELD_COMPENSATION_TICKET.POSITION)
                .fetchGroups(HELD_COMPENSATION_TICKET.COMPENSATION_ID, HELD_COMPENSATION_TICKET.TICKET_ID);
        return dsl.selectFrom(HELD_COMPENSATION).where(HELD_COMPENSATION.CANCELLATION_ID.eq(cancellationId)).orderBy(HELD_COMPENSATION.ID)
                .fetch(row -> new HeldCompensation(row.getBookingId(), new TicketCompensation(
                        row.getSessionId() == null ? PaymentHistoryCause.cancellation(reason) : PaymentHistoryCause.bundleDayShare(row.getSessionId()),
                        ticketIds.get(row.getId()), Money.of(row.getAmount()))));
    }

    private static OffsetDateTime toDatabaseTime(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }
}
