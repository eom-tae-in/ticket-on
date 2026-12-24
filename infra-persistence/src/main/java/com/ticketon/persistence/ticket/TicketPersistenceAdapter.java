package com.ticketon.persistence.ticket;

import static com.ticketon.persistence.jooq.Tables.TICKET;
import static com.ticketon.persistence.jooq.Tables.TICKET_PREVIOUS_QR_KEY;
import static com.ticketon.persistence.jooq.Tables.TICKET_SESSION;

import com.ticketon.application.ticket.port.out.TicketRepository;
import com.ticketon.domain.pricing.DiscountKind;
import com.ticketon.domain.pricing.Money;
import com.ticketon.domain.pricing.SessionPrice;
import com.ticketon.domain.pricing.TicketPrice;
import com.ticketon.domain.ticket.DeductionExemptionCause;
import com.ticketon.domain.ticket.PreviousQrKey;
import com.ticketon.domain.ticket.QrKey;
import com.ticketon.domain.ticket.Ticket;
import com.ticketon.domain.ticket.TicketCancellation;
import com.ticketon.domain.ticket.TicketCancellationReason;
import com.ticketon.domain.ticket.TicketParent;
import com.ticketon.domain.ticket.TicketParentKind;
import com.ticketon.domain.ticket.TicketParentNumber;
import com.ticketon.domain.ticket.TicketSession;
import com.ticketon.persistence.jooq.tables.records.TicketRecord;
import com.ticketon.persistence.jooq.tables.records.TicketSessionRecord;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.Record1;
import org.jooq.SelectSeekStep1;
import org.springframework.stereotype.Component;

/**
 * 티켓 저장소(ticket · ticket_session · ticket_previous_qr_key — V30) 어댑터. 공제 면제는 까닭마다 한 칸(exempt_*)이고, 회차는 티켓이 가진 순서를
 * position으로 지킨다. 회차 줄은 티켓 줄을 따라다니므로 티켓 줄만 잠근다.
 */
@Component
public class TicketPersistenceAdapter implements TicketRepository {

    private final DSLContext dsl;

    public TicketPersistenceAdapter(DSLContext dsl) {
        this.dsl = dsl;
    }

    @Override
    public List<Ticket> addAll(long eventId, List<Ticket> tickets) {
        List<Ticket> added = new ArrayList<>();
        for (Ticket ticket : tickets) {
            added.add(add(eventId, ticket));
        }
        return List.copyOf(added);
    }

    private Ticket add(long eventId, Ticket ticket) {
        if (ticket.id().isPresent()) {
            throw new IllegalArgumentException("이미 저장된 티켓입니다: " + ticket.id().getAsLong());
        }
        TicketRecord row = dsl.newRecord(TICKET);
        row.setEventId(eventId);
        row.setParentKind(ticket.parent().kind().name());
        row.setParentId(ticket.parent().id());
        row.setParentNumber(ticket.parent().number().value());
        row.setSequence(ticket.sequence());
        row.setZoneId(ticket.zoneId());
        row.setSeatId(toNullable(ticket.seatId()));
        ticket.price().ifPresent(price -> {
            row.setBasePrice(price.basePrice().won());
            row.setDiscountKind(price.discountKind().name());
            row.setDiscountAmount(price.discountAmount().won());
        });
        row.setQrKey(ticket.qrKey().value());
        setChangeableColumns(row, ticket);
        long ticketId = dsl.insertInto(TICKET).set(row).returningResult(TICKET.ID).fetchSingle().value1();
        for (int index = 0; index < ticket.sessions().size(); index++) {
            TicketSession session = ticket.sessions().get(index);
            dsl.insertInto(TICKET_SESSION)
                    .set(TICKET_SESSION.TICKET_ID, ticketId)
                    .set(TICKET_SESSION.POSITION, index + 1)
                    .set(TICKET_SESSION.SESSION_ID, session.sessionId())
                    .set(TICKET_SESSION.EVENT_ID, eventId)
                    .set(TICKET_SESSION.PURCHASED_PRICE, session.purchasedPrice().map(price -> price.amount().won()).orElse(null))
                    .set(TICKET_SESSION.FORFEITED_AT, session.forfeitedAt().map(TicketPersistenceAdapter::toDatabaseTime).orElse(null))
                    .execute();
        }
        return Ticket.restore(ticketId, ticket.parent(), ticket.sequence(), ticket.sessions(), ticket.zoneId(),
                toNullable(ticket.seatId()), ticket.price().orElse(null), ticket.partiallyRefundedAmount(),
                ticket.deductionExemptionCauses(), ticket.isCompensatedOnCancel(), ticket.cancellation().orElse(null), ticket.qrKey());
    }

    @Override
    public void update(Ticket ticket) {
        long ticketId = idOf(ticket);
        TicketRecord row = dsl.newRecord(TICKET);
        setChangeableColumns(row, ticket);
        int updated = dsl.update(TICKET).set(row).where(TICKET.ID.eq(ticketId)).execute();
        if (updated == 0) {
            throw new IllegalArgumentException("표에 없는 티켓입니다: " + ticketId);
        }
        for (TicketSession session : ticket.sessions()) {
            session.forfeitedAt().ifPresent(forfeitedAt -> dsl.update(TICKET_SESSION)
                    .set(TICKET_SESSION.FORFEITED_AT, toDatabaseTime(forfeitedAt))
                    .where(TICKET_SESSION.TICKET_ID.eq(ticketId))
                    .and(TICKET_SESSION.SESSION_ID.eq(session.sessionId()))
                    .execute());
        }
    }

    private static void setChangeableColumns(TicketRecord row, Ticket ticket) {
        Set<DeductionExemptionCause> causes = ticket.deductionExemptionCauses();
        row.setSeatId(ticket.seatId().isPresent() ? ticket.seatId().getAsLong() : null);
        row.setPartiallyRefundedAmount(ticket.partiallyRefundedAmount().won());
        row.setExemptPostponement(causes.contains(DeductionExemptionCause.POSTPONEMENT));
        row.setExemptVenueChange(causes.contains(DeductionExemptionCause.VENUE_CHANGE));
        row.setExemptSessionTimeChange(causes.contains(DeductionExemptionCause.SESSION_TIME_CHANGE));
        row.setExemptPerformerChange(causes.contains(DeductionExemptionCause.PERFORMER_CHANGE));
        row.setCompensatedOnCancel(ticket.isCompensatedOnCancel());
        ticket.cancellation().ifPresent(cancellation -> {
            row.setCancelledAt(toDatabaseTime(cancellation.cancelledAt()));
            row.setCancellationReason(cancellation.reason().name());
        });
    }

    @Override
    public void replaceQrKey(Ticket reissued, PreviousQrKey previous) {
        long ticketId = idOf(reissued);
        int replaced = dsl.update(TICKET)
                .set(TICKET.QR_KEY, reissued.qrKey().value())
                .where(TICKET.ID.eq(ticketId))
                .and(TICKET.QR_KEY.eq(previous.key().value()))
                .execute();
        if (replaced == 0) {
            throw new IllegalArgumentException("표의 지금 QR 열쇠가 바꾸려는 옛 열쇠와 다릅니다: 티켓 " + ticketId);
        }
        dsl.insertInto(TICKET_PREVIOUS_QR_KEY)
                .set(TICKET_PREVIOUS_QR_KEY.QR_KEY, previous.key().value())
                .set(TICKET_PREVIOUS_QR_KEY.TICKET_ID, ticketId)
                .set(TICKET_PREVIOUS_QR_KEY.REPLACED_AT, toDatabaseTime(previous.replacedAt()))
                .execute();
    }

    @Override
    public Optional<Ticket> findById(long ticketId) {
        return toTickets(rowsWhere(TICKET.ID.eq(ticketId)).fetch()).stream().findFirst();
    }

    @Override
    public Optional<Ticket> findByIdForUpdate(long ticketId) {
        return toTickets(rowsWhere(TICKET.ID.eq(ticketId)).forUpdate().fetch()).stream().findFirst();
    }

    @Override
    public Optional<Long> findEventIdOf(long ticketId) {
        return dsl.select(TICKET.EVENT_ID).from(TICKET).where(TICKET.ID.eq(ticketId)).fetchOptional(TICKET.EVENT_ID);
    }

    @Override
    public Optional<Ticket> findByCurrentQrKey(QrKey qrKey) {
        return toTickets(rowsWhere(TICKET.QR_KEY.eq(qrKey.value())).fetch()).stream().findFirst();
    }

    @Override
    public Optional<Ticket> findByPreviousQrKey(QrKey qrKey) {
        return toTickets(rowsWhere(TICKET.ID.eq(dsl.select(TICKET_PREVIOUS_QR_KEY.TICKET_ID)
                .from(TICKET_PREVIOUS_QR_KEY)
                .where(TICKET_PREVIOUS_QR_KEY.QR_KEY.eq(qrKey.value())))).fetch()).stream().findFirst();
    }

    @Override
    public long eventIdOf(long ticketId) {
        return dsl.select(TICKET.EVENT_ID).from(TICKET).where(TICKET.ID.eq(ticketId)).fetchOptional(TICKET.EVENT_ID)
                .orElseThrow(() -> new IllegalArgumentException("표에 없는 티켓입니다: " + ticketId));
    }

    @Override
    public List<Ticket> findByParent(TicketParentKind parentKind, long parentId) {
        return toTickets(rowsWhere(isChildOf(parentKind, parentId)).fetch());
    }

    @Override
    public List<Ticket> findByParents(TicketParentKind parentKind, List<Long> parentIds) {
        return toTickets(dsl.selectFrom(TICKET)
                .where(TICKET.PARENT_KIND.eq(parentKind.name()))
                .and(TICKET.PARENT_ID.in(parentIds))
                .orderBy(TICKET.PARENT_ID, TICKET.SEQUENCE)
                .fetch());
    }

    @Override
    public List<Ticket> findByParentForUpdate(TicketParentKind parentKind, long parentId) {
        return toTickets(rowsWhere(isChildOf(parentKind, parentId)).forUpdate().fetch());
    }

    @Override
    public Set<Long> findSeatIdsWithLiveTicket(Set<Long> seatIds) {
        return dsl.selectDistinct(TICKET.SEAT_ID)
                .from(TICKET)
                .where(TICKET.SEAT_ID.in(seatIds))
                .and(TICKET.CANCELLED_AT.isNull())
                .fetchSet(Record1::value1);
    }

    @Override
    public List<Long> findParentIdsWithLiveTicketIn(TicketParentKind parentKind, Collection<Long> sessionIds) {
        return dsl.selectDistinct(TICKET.PARENT_ID)
                .from(TICKET)
                .join(TICKET_SESSION).on(TICKET_SESSION.TICKET_ID.eq(TICKET.ID))
                .where(TICKET.PARENT_KIND.eq(parentKind.name()))
                .and(TICKET.CANCELLED_AT.isNull())
                .and(TICKET_SESSION.SESSION_ID.in(sessionIds))
                .and(TICKET_SESSION.FORFEITED_AT.isNull())
                .orderBy(TICKET.PARENT_ID)
                .fetch(TICKET.PARENT_ID);
    }

    @Override
    public boolean existsLiveTicketInSession(long sessionId) {
        return dsl.fetchExists(dsl.selectOne()
                .from(TICKET_SESSION)
                .join(TICKET).on(TICKET.ID.eq(TICKET_SESSION.TICKET_ID))
                .where(TICKET_SESSION.SESSION_ID.eq(sessionId))
                .and(TICKET.CANCELLED_AT.isNull()));
    }

    @Override
    public boolean existsLiveTicketInZone(long zoneId) {
        return dsl.fetchExists(TICKET, TICKET.ZONE_ID.eq(zoneId).and(TICKET.CANCELLED_AT.isNull()));
    }

    @Override
    public boolean existsAnyTicketInEvent(long eventId) {
        return dsl.fetchExists(TICKET, TICKET.EVENT_ID.eq(eventId));
    }

    private static Condition isChildOf(TicketParentKind parentKind, long parentId) {
        return TICKET.PARENT_KIND.eq(parentKind.name()).and(TICKET.PARENT_ID.eq(parentId));
    }

    /** 한 부모의 티켓은 순번 순서로 읽고 잠근다. 나머지 조회는 한 줄이라 순서가 뜻이 없다. */
    private SelectSeekStep1<TicketRecord, Integer> rowsWhere(Condition condition) {
        return dsl.selectFrom(TICKET).where(condition).orderBy(TICKET.SEQUENCE);
    }

    private List<Ticket> toTickets(List<TicketRecord> rows) {
        List<Long> ticketIds = rows.stream().map(TicketRecord::getId).toList();
        Map<Long, List<TicketSession>> sessionsByTicket = dsl.selectFrom(TICKET_SESSION)
                .where(TICKET_SESSION.TICKET_ID.in(ticketIds))
                .orderBy(TICKET_SESSION.TICKET_ID, TICKET_SESSION.POSITION)
                .fetchGroups(TICKET_SESSION.TICKET_ID, TicketPersistenceAdapter::toSession);
        return rows.stream().map(row -> toTicket(row, sessionsByTicket.get(row.getId()))).toList();
    }

    private static TicketSession toSession(org.jooq.Record row) {
        TicketSessionRecord session = row.into(TICKET_SESSION);
        return TicketSession.restore(session.getSessionId(),
                session.getPurchasedPrice() == null ? null : new SessionPrice(Money.of(session.getPurchasedPrice())),
                session.getForfeitedAt() == null ? null : session.getForfeitedAt().toInstant());
    }

    private static Ticket toTicket(TicketRecord row, List<TicketSession> sessions) {
        TicketParent parent = new TicketParent(TicketParentKind.valueOf(row.getParentKind()), row.getParentId(),
                TicketParentNumber.of(row.getParentNumber()));
        TicketPrice price = row.getBasePrice() == null ? null
                : new TicketPrice(Money.of(row.getBasePrice()), DiscountKind.valueOf(row.getDiscountKind()),
                        Money.of(row.getDiscountAmount()));
        TicketCancellation cancellation = row.getCancelledAt() == null ? null
                : new TicketCancellation(row.getCancelledAt().toInstant(), TicketCancellationReason.valueOf(row.getCancellationReason()));
        return Ticket.restore(row.getId(), parent, row.getSequence(), sessions, row.getZoneId(), row.getSeatId(), price,
                Money.of(row.getPartiallyRefundedAmount()), exemptionCauses(row), row.getCompensatedOnCancel(), cancellation,
                new QrKey(row.getQrKey()));
    }

    private static Set<DeductionExemptionCause> exemptionCauses(TicketRecord row) {
        Set<DeductionExemptionCause> causes = EnumSet.noneOf(DeductionExemptionCause.class);
        if (row.getExemptPostponement()) {
            causes.add(DeductionExemptionCause.POSTPONEMENT);
        }
        if (row.getExemptVenueChange()) {
            causes.add(DeductionExemptionCause.VENUE_CHANGE);
        }
        if (row.getExemptSessionTimeChange()) {
            causes.add(DeductionExemptionCause.SESSION_TIME_CHANGE);
        }
        if (row.getExemptPerformerChange()) {
            causes.add(DeductionExemptionCause.PERFORMER_CHANGE);
        }
        return causes;
    }

    private static long idOf(Ticket ticket) {
        return ticket.id().orElseThrow(() -> new IllegalArgumentException("저장 전 티켓은 고쳐 쓸 수 없습니다"));
    }

    private static Long toNullable(OptionalLong value) {
        return value.isPresent() ? value.getAsLong() : null;
    }

    private static OffsetDateTime toDatabaseTime(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }
}
