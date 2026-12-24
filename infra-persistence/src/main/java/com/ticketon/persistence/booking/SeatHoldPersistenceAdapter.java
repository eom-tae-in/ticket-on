package com.ticketon.persistence.booking;

import static com.ticketon.persistence.jooq.Tables.BOOKING;
import static com.ticketon.persistence.jooq.Tables.SEAT_HOLD;
import static com.ticketon.persistence.jooq.Tables.SEAT_HOLD_REPLACED_TICKET;
import static com.ticketon.persistence.jooq.Tables.SEAT_HOLD_SESSION;
import static com.ticketon.persistence.jooq.Tables.SEAT_HOLD_SPARE_EARLY_BIRD;
import static com.ticketon.persistence.jooq.Tables.SEAT_HOLD_TICKET;

import com.ticketon.application.booking.port.out.SeatHoldRepository;
import com.ticketon.domain.booking.BookingPaymentStatus;
import com.ticketon.domain.booking.HeldEarlyBird;
import com.ticketon.domain.booking.HeldTicket;
import com.ticketon.domain.booking.RegularPriceConfirmation;
import com.ticketon.domain.booking.SeatHold;
import com.ticketon.domain.booking.SeatHoldStatus;
import com.ticketon.domain.booking.SeatHoldTimer;
import com.ticketon.domain.booking.SeatHoldTimerStage;
import com.ticketon.domain.booking.TicketReplacement;
import com.ticketon.domain.pricing.Money;
import com.ticketon.persistence.jooq.tables.records.SeatHoldRecord;
import com.ticketon.persistence.jooq.tables.records.SeatHoldTicketRecord;
import com.ticketon.persistence.pricing.DiscountColumns;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.stream.Stream;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.ResultQuery;
import org.jooq.SelectConditionStep;
import org.jooq.impl.DSL;
import org.springframework.stereotype.Component;

/**
 * 선점 저장소(seat_hold · seat_hold_session · seat_hold_ticket · seat_hold_spare_early_bird — V35, seat_hold_replaced_ticket — V45) 어댑터. 담긴 티켓과 남은 몫은 값의 묶음이라 고칠 때
 * 줄을 지우고 지금 값으로 다시 넣는다(많아야 1회 선택 매수만큼이다). 고치는 흐름은 선점 줄을 잠그고 읽은 뒤 부른다.
 */
@Component
public class SeatHoldPersistenceAdapter implements SeatHoldRepository {

    private final DSLContext dsl;

    public SeatHoldPersistenceAdapter(DSLContext dsl) {
        this.dsl = dsl;
    }

    @Override
    public SeatHold add(SeatHold newHold) {
        if (newHold.id().isPresent()) {
            throw new IllegalArgumentException("이미 저장된 선점입니다: " + newHold.id().getAsLong());
        }
        long holdId = dsl.insertInto(SEAT_HOLD)
                .set(SEAT_HOLD.EVENT_ID, newHold.eventId())
                .set(SEAT_HOLD.AUDIENCE_ACCOUNT_ID, newHold.audienceAccountId())
                .set(SEAT_HOLD.BUNDLE_PRODUCT_ID, newHold.bundleProductId().isPresent() ? newHold.bundleProductId().getAsLong() : null)
                .set(SEAT_HOLD.CHANGED_BOOKING_ID, newHold.replacement().map(TicketReplacement::bookingId).orElse(null))
                .set(SEAT_HOLD.STATUS, newHold.status().name())
                .set(SEAT_HOLD.TIMER_STAGE, newHold.timer().stage().name())
                .set(SEAT_HOLD.EXPIRES_AT, expiresAt(newHold.timer()))
                .set(SEAT_HOLD.SELECTION_TIME_LEFT_MILLIS, selectionTimeLeftMillis(newHold.timer()))
                .returningResult(SEAT_HOLD.ID)
                .fetchSingle()
                .value1();
        for (long sessionId : newHold.sessionIds()) {
            dsl.insertInto(SEAT_HOLD_SESSION)
                    .set(SEAT_HOLD_SESSION.HOLD_ID, holdId)
                    .set(SEAT_HOLD_SESSION.SESSION_ID, sessionId)
                    .set(SEAT_HOLD_SESSION.EVENT_ID, newHold.eventId())
                    .execute();
        }
        List<Long> replacedTicketIds = newHold.replacement().map(TicketReplacement::ticketIds).orElse(List.of());
        for (int index = 0; index < replacedTicketIds.size(); index++) {
            dsl.insertInto(SEAT_HOLD_REPLACED_TICKET)
                    .set(SEAT_HOLD_REPLACED_TICKET.HOLD_ID, holdId)
                    .set(SEAT_HOLD_REPLACED_TICKET.POSITION, index + 1)
                    .set(SEAT_HOLD_REPLACED_TICKET.EVENT_ID, newHold.eventId())
                    .set(SEAT_HOLD_REPLACED_TICKET.TICKET_ID, replacedTicketIds.get(index))
                    .execute();
        }
        insertTicketsAndSpares(holdId, newHold);
        return SeatHold.restore(holdId, newHold.eventId(), newHold.audienceAccountId(), newHold.sessionIds(),
                newHold.bundleProductId().isPresent() ? newHold.bundleProductId().getAsLong() : null, newHold.status(), newHold.timer(),
                newHold.tickets(), newHold.spareEarlyBirds(), newHold.replacement().orElse(null));
    }

    @Override
    public void update(SeatHold hold) {
        long holdId = hold.id().orElseThrow(() -> new IllegalArgumentException("저장 전 선점은 고쳐 쓸 수 없습니다"));
        int updated = dsl.update(SEAT_HOLD)
                .set(SEAT_HOLD.STATUS, hold.status().name())
                .set(SEAT_HOLD.TIMER_STAGE, hold.timer().stage().name())
                .set(SEAT_HOLD.EXPIRES_AT, expiresAt(hold.timer()))
                .set(SEAT_HOLD.SELECTION_TIME_LEFT_MILLIS, selectionTimeLeftMillis(hold.timer()))
                .where(SEAT_HOLD.ID.eq(holdId))
                .execute();
        if (updated == 0) {
            throw new IllegalArgumentException("표에 없는 선점입니다: " + holdId);
        }
        dsl.deleteFrom(SEAT_HOLD_TICKET).where(SEAT_HOLD_TICKET.HOLD_ID.eq(holdId)).execute();
        dsl.deleteFrom(SEAT_HOLD_SPARE_EARLY_BIRD).where(SEAT_HOLD_SPARE_EARLY_BIRD.HOLD_ID.eq(holdId)).execute();
        insertTicketsAndSpares(holdId, hold);
    }

    @Override
    public Optional<SeatHold> findById(long holdId) {
        return find(rows(SEAT_HOLD.ID.eq(holdId)));
    }

    @Override
    public Optional<SeatHold> findByIdForUpdate(long holdId) {
        return find(rows(SEAT_HOLD.ID.eq(holdId)).forUpdate());
    }

    @Override
    public Optional<SeatHold> findActiveForUpdate(long eventId, long audienceAccountId) {
        return find(rows(SEAT_HOLD.EVENT_ID.eq(eventId)
                .and(SEAT_HOLD.AUDIENCE_ACCOUNT_ID.eq(audienceAccountId))
                .and(SEAT_HOLD.STATUS.eq(SeatHoldStatus.ACTIVE.name()))).forUpdate());
    }

    @Override
    public List<Long> findIdsDueToExpire(Instant now) {
        return idsDueToExpire(DSL.noCondition(), now);
    }

    @Override
    public List<Long> findIdsDueToExpireInEvent(long eventId, Instant now) {
        return idsDueToExpire(SEAT_HOLD.EVENT_ID.eq(eventId), now);
    }

    /** 상태와 단계는 부분 색인(seat_hold_expiry_ix · seat_hold_payment_expiry_ix)의 조건 그대로 적는다 — 값을 묶어 보내면 색인을 쓰지 못할 수 있다. */
    private List<Long> idsDueToExpire(Condition scope, Instant now) {
        Condition overdue = scope.and(SEAT_HOLD.STATUS.eq(DSL.inline(SeatHoldStatus.ACTIVE.name())))
                .and(SEAT_HOLD.EXPIRES_AT.le(now.atOffset(ZoneOffset.UTC)));
        Condition choosing = SEAT_HOLD.TIMER_STAGE.eq(DSL.inline(SeatHoldTimerStage.SEAT_SELECTION.name()));
        Condition abandonedPayment = SEAT_HOLD.TIMER_STAGE.eq(DSL.inline(SeatHoldTimerStage.PAYMENT.name()))
                .andNotExists(DSL.selectOne()
                        .from(BOOKING)
                        .where(BOOKING.SEAT_HOLD_ID.eq(SEAT_HOLD.ID))
                        .and(BOOKING.STATUS.eq(BookingPaymentStatus.NEEDS_CONFIRMATION.name())));
        return Stream.of(choosing, abandonedPayment)
                .flatMap(stage -> dsl.select(SEAT_HOLD.ID)
                        .from(SEAT_HOLD)
                        .where(overdue.and(stage))
                        .orderBy(SEAT_HOLD.EXPIRES_AT, SEAT_HOLD.ID)
                        .fetch(SEAT_HOLD.ID)
                        .stream())
                .toList();
    }

    private SelectConditionStep<SeatHoldRecord> rows(Condition condition) {
        return dsl.selectFrom(SEAT_HOLD).where(condition);
    }

    private Optional<SeatHold> find(ResultQuery<SeatHoldRecord> query) {
        return query.fetchOptional().map(this::toSeatHold);
    }

    private SeatHold toSeatHold(SeatHoldRecord row) {
        long holdId = row.getId();
        List<Long> sessionIds = dsl.select(SEAT_HOLD_SESSION.SESSION_ID)
                .from(SEAT_HOLD_SESSION)
                .where(SEAT_HOLD_SESSION.HOLD_ID.eq(holdId))
                .fetch(SEAT_HOLD_SESSION.SESSION_ID);
        List<HeldTicket> tickets = dsl.selectFrom(SEAT_HOLD_TICKET)
                .where(SEAT_HOLD_TICKET.HOLD_ID.eq(holdId))
                .orderBy(SEAT_HOLD_TICKET.SEQUENCE_NUMBER)
                .fetch(SeatHoldPersistenceAdapter::toHeldTicket);
        List<HeldEarlyBird> spares = dsl.selectFrom(SEAT_HOLD_SPARE_EARLY_BIRD)
                .where(SEAT_HOLD_SPARE_EARLY_BIRD.HOLD_ID.eq(holdId))
                .orderBy(SEAT_HOLD_SPARE_EARLY_BIRD.SEQUENCE_NUMBER)
                .fetch(spare -> new HeldEarlyBird(spare.getEarlyBirdId(),
                        DiscountColumns.toDiscount(spare.getDiscountKind(), spare.getDiscountValue())));
        SeatHoldTimer timer = new SeatHoldTimer(SeatHoldTimerStage.valueOf(row.getTimerStage()), row.getExpiresAt().toInstant(),
                Optional.ofNullable(row.getSelectionTimeLeftMillis()).map(Duration::ofMillis));
        return SeatHold.restore(holdId, row.getEventId(), row.getAudienceAccountId(), sessionIds, row.getBundleProductId(),
                SeatHoldStatus.valueOf(row.getStatus()), timer, tickets, spares, toReplacement(row));
    }

    /** 새 예매의 선점이면 null이다. */
    private TicketReplacement toReplacement(SeatHoldRecord row) {
        if (row.getChangedBookingId() == null) {
            return null;
        }
        return new TicketReplacement(row.getChangedBookingId(), dsl.select(SEAT_HOLD_REPLACED_TICKET.TICKET_ID)
                .from(SEAT_HOLD_REPLACED_TICKET)
                .where(SEAT_HOLD_REPLACED_TICKET.HOLD_ID.eq(row.getId()))
                .orderBy(SEAT_HOLD_REPLACED_TICKET.POSITION)
                .fetch(SEAT_HOLD_REPLACED_TICKET.TICKET_ID));
    }

    private static HeldTicket toHeldTicket(SeatHoldTicketRecord row) {
        Optional<HeldEarlyBird> earlyBird = Optional.ofNullable(row.getEarlyBirdId())
                .map(earlyBirdId -> new HeldEarlyBird(earlyBirdId, DiscountColumns.toDiscount(row.getDiscountKind(), row.getDiscountValue())));
        return new HeldTicket(row.getZoneId(), row.getSeatId() == null ? OptionalLong.empty() : OptionalLong.of(row.getSeatId()),
                Money.of(row.getBasePrice()), earlyBird, RegularPriceConfirmation.valueOf(row.getRegularPriceConfirmation()));
    }

    private void insertTicketsAndSpares(long holdId, SeatHold hold) {
        for (int order = 0; order < hold.tickets().size(); order++) {
            HeldTicket ticket = hold.tickets().get(order);
            dsl.insertInto(SEAT_HOLD_TICKET)
                    .set(SEAT_HOLD_TICKET.HOLD_ID, holdId)
                    .set(SEAT_HOLD_TICKET.SEQUENCE_NUMBER, order)
                    .set(SEAT_HOLD_TICKET.EVENT_ID, hold.eventId())
                    .set(SEAT_HOLD_TICKET.ZONE_ID, ticket.zoneId())
                    .set(SEAT_HOLD_TICKET.SEAT_ID, ticket.seatId().isPresent() ? ticket.seatId().getAsLong() : null)
                    .set(SEAT_HOLD_TICKET.BASE_PRICE, ticket.basePrice().won())
                    .set(SEAT_HOLD_TICKET.EARLY_BIRD_ID, ticket.earlyBird().map(HeldEarlyBird::earlyBirdId).orElse(null))
                    .set(SEAT_HOLD_TICKET.DISCOUNT_KIND, ticket.earlyBird().map(held -> DiscountColumns.kindOf(held.discount())).orElse(null))
                    .set(SEAT_HOLD_TICKET.DISCOUNT_VALUE, ticket.earlyBird().map(held -> DiscountColumns.valueOf(held.discount())).orElse(null))
                    .set(SEAT_HOLD_TICKET.REGULAR_PRICE_CONFIRMATION, ticket.regularPriceConfirmation().name())
                    .execute();
        }
        for (int order = 0; order < hold.spareEarlyBirds().size(); order++) {
            HeldEarlyBird spare = hold.spareEarlyBirds().get(order);
            dsl.insertInto(SEAT_HOLD_SPARE_EARLY_BIRD)
                    .set(SEAT_HOLD_SPARE_EARLY_BIRD.HOLD_ID, holdId)
                    .set(SEAT_HOLD_SPARE_EARLY_BIRD.SEQUENCE_NUMBER, order)
                    .set(SEAT_HOLD_SPARE_EARLY_BIRD.EVENT_ID, hold.eventId())
                    .set(SEAT_HOLD_SPARE_EARLY_BIRD.EARLY_BIRD_ID, spare.earlyBirdId())
                    .set(SEAT_HOLD_SPARE_EARLY_BIRD.DISCOUNT_KIND, DiscountColumns.kindOf(spare.discount()))
                    .set(SEAT_HOLD_SPARE_EARLY_BIRD.DISCOUNT_VALUE, DiscountColumns.valueOf(spare.discount()))
                    .execute();
        }
    }

    private static OffsetDateTime expiresAt(SeatHoldTimer timer) {
        return timer.expiresAt().atOffset(ZoneOffset.UTC);
    }

    /** 1밀리초가 안 되게 남았어도 0으로 적지 않는다 — 남은 시간은 0보다 커야 한다. */
    private static Long selectionTimeLeftMillis(SeatHoldTimer timer) {
        return timer.selectionTimeLeftAtPaymentOpen().map(left -> Math.max(1, left.toMillis())).orElse(null);
    }
}
