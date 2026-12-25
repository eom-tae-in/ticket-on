package com.ticketon.persistence.booking;

import static com.ticketon.persistence.jooq.Tables.BOOKING;
import static com.ticketon.persistence.jooq.Tables.BOOKING_CONSENT;
import static com.ticketon.persistence.jooq.Tables.BOOKING_REPLACED_TICKET;
import static com.ticketon.persistence.jooq.Tables.BOOKING_TICKET;
import static com.ticketon.persistence.jooq.Tables.BOOKING_TICKET_SESSION;

import com.ticketon.application.booking.port.out.BookingRepository;
import com.ticketon.domain.booking.BookedTicket;
import com.ticketon.domain.booking.BookedTicket.BookedSession;
import com.ticketon.domain.booking.BookerAgeGroup;
import com.ticketon.domain.booking.Booking;
import com.ticketon.domain.booking.Booking.ApprovalRequest;
import com.ticketon.domain.booking.BookingConsentItem;
import com.ticketon.domain.booking.BookingNumber;
import com.ticketon.domain.booking.BookingPaymentFailure;
import com.ticketon.domain.booking.BookingPaymentStatus;
import com.ticketon.domain.booking.TicketReplacement;
import com.ticketon.domain.pricing.DiscountKind;
import com.ticketon.domain.pricing.Money;
import com.ticketon.domain.pricing.SessionPrice;
import com.ticketon.domain.pricing.TicketPrice;
import com.ticketon.persistence.jooq.tables.records.BookingRecord;
import com.ticketon.persistence.jooq.tables.records.BookingTicketRecord;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import org.jooq.DSLContext;
import org.jooq.impl.DSL;
import org.springframework.stereotype.Component;

/** 예매 건 저장소(booking · booking_ticket · booking_ticket_session · booking_consent — V45 · V37, booking_replaced_ticket — V45) 어댑터. 산 것과 확인은 넣을 때만 쓴다. */
@Component
public class BookingPersistenceAdapter implements BookingRepository {

    private final DSLContext dsl;

    public BookingPersistenceAdapter(DSLContext dsl) {
        this.dsl = dsl;
    }

    @Override
    public Booking add(Booking newBooking) {
        if (newBooking.id().isPresent()) {
            throw new IllegalArgumentException("이미 저장된 예매 건입니다: " + newBooking.id().getAsLong());
        }
        long bookingId = dsl.insertInto(BOOKING)
                .set(BOOKING.BOOKING_NUMBER, newBooking.number().value())
                .set(BOOKING.EVENT_ID, newBooking.eventId())
                .set(BOOKING.AUDIENCE_ACCOUNT_ID, newBooking.audienceAccountId())
                .set(BOOKING.SEAT_HOLD_ID, newBooking.seatHoldId())
                .set(BOOKING.BUNDLE_PRODUCT_ID, toNullable(newBooking.bundleProductId()))
                .set(BOOKING.CHANGED_BOOKING_ID, newBooking.replacement().map(TicketReplacement::bookingId).orElse(null))
                .set(BOOKING.AGE_GROUP, newBooking.ageGroup().name())
                .set(BOOKING.REQUESTED_AT, toDatabaseTime(newBooking.requestedAt()))
                .set(BOOKING.STATUS, newBooking.status().name())
                .returningResult(BOOKING.ID)
                .fetchSingle()
                .value1();
        for (int index = 0; index < newBooking.tickets().size(); index++) {
            addTicket(newBooking.eventId(), bookingId, index + 1, newBooking.tickets().get(index));
        }
        for (BookingConsentItem item : newBooking.consents()) {
            dsl.insertInto(BOOKING_CONSENT)
                    .set(BOOKING_CONSENT.BOOKING_ID, bookingId)
                    .set(BOOKING_CONSENT.ITEM, item.name())
                    .set(BOOKING_CONSENT.AGREED_AT, toDatabaseTime(newBooking.requestedAt()))
                    .execute();
        }
        List<Long> replacedTicketIds = newBooking.replacement().map(TicketReplacement::ticketIds).orElse(List.of());
        for (int index = 0; index < replacedTicketIds.size(); index++) {
            dsl.insertInto(BOOKING_REPLACED_TICKET)
                    .set(BOOKING_REPLACED_TICKET.BOOKING_ID, bookingId)
                    .set(BOOKING_REPLACED_TICKET.POSITION, index + 1)
                    .set(BOOKING_REPLACED_TICKET.EVENT_ID, newBooking.eventId())
                    .set(BOOKING_REPLACED_TICKET.TICKET_ID, replacedTicketIds.get(index))
                    .execute();
        }
        return Booking.restore(bookingId, newBooking.number(), newBooking.eventId(), newBooking.audienceAccountId(), newBooking.seatHoldId(),
                toNullable(newBooking.bundleProductId()), newBooking.ageGroup(), newBooking.tickets(), newBooking.consents(),
                newBooking.requestedAt(), newBooking.status(), null, null, null, newBooking.replacement().orElse(null));
    }

    private void addTicket(long eventId, long bookingId, int sequence, BookedTicket ticket) {
        dsl.insertInto(BOOKING_TICKET)
                .set(BOOKING_TICKET.BOOKING_ID, bookingId)
                .set(BOOKING_TICKET.SEQUENCE, sequence)
                .set(BOOKING_TICKET.EVENT_ID, eventId)
                .set(BOOKING_TICKET.ZONE_ID, ticket.zoneId())
                .set(BOOKING_TICKET.SEAT_ID, toNullable(ticket.seatId()))
                .set(BOOKING_TICKET.BASE_PRICE, ticket.price().basePrice().won())
                .set(BOOKING_TICKET.DISCOUNT_KIND, ticket.price().discountKind().name())
                .set(BOOKING_TICKET.DISCOUNT_AMOUNT, ticket.price().discountAmount().won())
                .execute();
        for (int index = 0; index < ticket.sessions().size(); index++) {
            BookedSession session = ticket.sessions().get(index);
            dsl.insertInto(BOOKING_TICKET_SESSION)
                    .set(BOOKING_TICKET_SESSION.BOOKING_ID, bookingId)
                    .set(BOOKING_TICKET_SESSION.SEQUENCE, sequence)
                    .set(BOOKING_TICKET_SESSION.POSITION, index + 1)
                    .set(BOOKING_TICKET_SESSION.EVENT_ID, eventId)
                    .set(BOOKING_TICKET_SESSION.SESSION_ID, session.sessionId())
                    .set(BOOKING_TICKET_SESSION.PRICE, session.price().amount().won())
                    .execute();
        }
    }

    @Override
    public void update(Booking booking) {
        long bookingId = booking.id().orElseThrow(() -> new IllegalArgumentException("저장 전 예매 건은 고쳐 쓸 수 없습니다"));
        int updated = dsl.update(BOOKING)
                .set(BOOKING.STATUS, booking.status().name())
                .set(BOOKING.FAILURE_CODE, booking.failure().map(BookingPaymentFailure::code).orElse(null))
                .set(BOOKING.FAILURE_MESSAGE, booking.failure().map(BookingPaymentFailure::message).orElse(null))
                .set(BOOKING.PAYMENT_KEY, booking.approvalRequest().map(ApprovalRequest::paymentKey).orElse(null))
                .set(BOOKING.APPROVAL_REQUESTED_AT, booking.approvalRequest().map(approval -> toDatabaseTime(approval.requestedAt())).orElse(null))
                .set(BOOKING.PAID_AT, booking.paidAt().map(BookingPersistenceAdapter::toDatabaseTime).orElse(null))
                .where(BOOKING.ID.eq(bookingId))
                .execute();
        if (updated == 0) {
            throw new IllegalArgumentException("표에 없는 예매 건입니다: " + bookingId);
        }
    }

    @Override
    public Optional<Booking> findUnsettledByHoldForUpdate(long seatHoldId) {
        return dsl.selectFrom(BOOKING)
                .where(BOOKING.SEAT_HOLD_ID.eq(seatHoldId))
                .and(BOOKING.STATUS.in(BookingPaymentStatus.AWAITING_PAYMENT.name(), BookingPaymentStatus.NEEDS_CONFIRMATION.name()))
                .forUpdate()
                .fetchOptional(this::toBooking);
    }

    @Override
    public Optional<Booking> findByNumber(BookingNumber number) {
        return dsl.selectFrom(BOOKING).where(BOOKING.BOOKING_NUMBER.eq(number.value())).fetchOptional(this::toBooking);
    }

    @Override
    public Optional<Booking> findById(long bookingId) {
        return dsl.selectFrom(BOOKING).where(BOOKING.ID.eq(bookingId)).fetchOptional(this::toBooking);
    }

    @Override
    public Map<Long, Long> findAudienceAccountIds(Collection<Long> bookingIds) {
        return dsl.select(BOOKING.ID, BOOKING.AUDIENCE_ACCOUNT_ID)
                .from(BOOKING)
                .where(BOOKING.ID.in(bookingIds))
                .fetchMap(BOOKING.ID, BOOKING.AUDIENCE_ACCOUNT_ID);
    }

    @Override
    public List<Booking> findPaidByAudience(long audienceAccountId) {
        return dsl.selectFrom(BOOKING)
                .where(BOOKING.AUDIENCE_ACCOUNT_ID.eq(audienceAccountId))
                .and(BOOKING.STATUS.eq(BookingPaymentStatus.PAID.name()))
                .and(BOOKING.CHANGED_BOOKING_ID.isNull())
                .orderBy(BOOKING.PAID_AT.desc(), BOOKING.ID.desc())
                .fetch(this::toBooking);
    }

    @Override
    public Optional<Booking> findByIdForUpdate(long bookingId) {
        return dsl.selectFrom(BOOKING).where(BOOKING.ID.eq(bookingId)).forUpdate().fetchOptional(this::toBooking);
    }

    @Override
    public List<Booking> findUnconfirmedRequestedBy(Instant requestedBy) {
        return dsl.selectFrom(BOOKING)
                .where(BOOKING.STATUS.eq(DSL.inline(BookingPaymentStatus.NEEDS_CONFIRMATION.name())))
                .and(BOOKING.APPROVAL_REQUESTED_AT.le(toDatabaseTime(requestedBy)))
                .orderBy(BOOKING.APPROVAL_REQUESTED_AT, BOOKING.ID)
                .fetch(this::toBooking);
    }

    @Override
    public List<Long> findPaidIds(long eventId, long audienceAccountId) {
        return dsl.select(BOOKING.ID)
                .from(BOOKING)
                .where(BOOKING.EVENT_ID.eq(eventId))
                .and(BOOKING.AUDIENCE_ACCOUNT_ID.eq(audienceAccountId))
                .and(BOOKING.STATUS.eq(BookingPaymentStatus.PAID.name()))
                .and(BOOKING.CHANGED_BOOKING_ID.isNull())
                .orderBy(BOOKING.ID)
                .fetch(BOOKING.ID);
    }

    @Override
    public void recordChangeIssued(long changeBookingId, List<Long> newTicketIds) {
        for (int index = 0; index < newTicketIds.size(); index++) {
            int updated = dsl.update(BOOKING_REPLACED_TICKET)
                    .set(BOOKING_REPLACED_TICKET.NEW_TICKET_ID, newTicketIds.get(index))
                    .where(BOOKING_REPLACED_TICKET.BOOKING_ID.eq(changeBookingId))
                    .and(BOOKING_REPLACED_TICKET.POSITION.eq(index + 1))
                    .execute();
            if (updated == 0) {
                throw new IllegalArgumentException("바꿀 티켓보다 새 티켓이 많습니다: 예매 건 " + changeBookingId + ", " + newTicketIds);
            }
        }
    }

    @Override
    public Map<Long, Booking> findChangePaymentsByNewTicket(long changedBookingId) {
        Map<Long, List<Long>> newTicketIds = dsl.select(BOOKING.ID, BOOKING_REPLACED_TICKET.NEW_TICKET_ID)
                .from(BOOKING)
                .join(BOOKING_REPLACED_TICKET).on(BOOKING_REPLACED_TICKET.BOOKING_ID.eq(BOOKING.ID))
                .where(BOOKING.CHANGED_BOOKING_ID.eq(changedBookingId))
                .and(BOOKING_REPLACED_TICKET.NEW_TICKET_ID.isNotNull())
                .fetchGroups(BOOKING.ID, BOOKING_REPLACED_TICKET.NEW_TICKET_ID);
        Map<Long, Booking> payments = new HashMap<>();
        newTicketIds.forEach((changeBookingId, ticketIds) -> {
            Booking change = findById(changeBookingId).orElseThrow();
            ticketIds.forEach(ticketId -> payments.put(ticketId, change));
        });
        return payments;
    }

    private Booking toBooking(BookingRecord row) {
        long bookingId = row.getId();
        Map<Integer, List<BookedSession>> sessions = dsl.selectFrom(BOOKING_TICKET_SESSION)
                .where(BOOKING_TICKET_SESSION.BOOKING_ID.eq(bookingId))
                .orderBy(BOOKING_TICKET_SESSION.SEQUENCE, BOOKING_TICKET_SESSION.POSITION)
                .fetchGroups(BOOKING_TICKET_SESSION.SEQUENCE,
                        session -> new BookedSession(session.getSessionId(), new SessionPrice(Money.of(session.getPrice()))));
        List<BookedTicket> tickets = dsl.selectFrom(BOOKING_TICKET)
                .where(BOOKING_TICKET.BOOKING_ID.eq(bookingId))
                .orderBy(BOOKING_TICKET.SEQUENCE)
                .fetch(ticket -> toTicket(ticket, sessions.get(ticket.getSequence())));
        Set<BookingConsentItem> consents = dsl.select(BOOKING_CONSENT.ITEM)
                .from(BOOKING_CONSENT)
                .where(BOOKING_CONSENT.BOOKING_ID.eq(bookingId))
                .fetchSet(item -> BookingConsentItem.valueOf(item.value1()));
        return Booking.restore(bookingId, new BookingNumber(row.getBookingNumber()), row.getEventId(), row.getAudienceAccountId(),
                row.getSeatHoldId(), row.getBundleProductId(), BookerAgeGroup.valueOf(row.getAgeGroup()), tickets, consents,
                row.getRequestedAt().toInstant(), BookingPaymentStatus.valueOf(row.getStatus()),
                row.getFailureCode() == null ? null : new BookingPaymentFailure(row.getFailureCode(), row.getFailureMessage()),
                row.getPaymentKey() == null ? null : new ApprovalRequest(row.getPaymentKey(), row.getApprovalRequestedAt().toInstant()),
                row.getPaidAt() == null ? null : row.getPaidAt().toInstant(), toReplacement(row));
    }

    /** 새 예매면 null이다. */
    private TicketReplacement toReplacement(BookingRecord row) {
        if (row.getChangedBookingId() == null) {
            return null;
        }
        return new TicketReplacement(row.getChangedBookingId(), dsl.select(BOOKING_REPLACED_TICKET.TICKET_ID)
                .from(BOOKING_REPLACED_TICKET)
                .where(BOOKING_REPLACED_TICKET.BOOKING_ID.eq(row.getId()))
                .orderBy(BOOKING_REPLACED_TICKET.POSITION)
                .fetch(BOOKING_REPLACED_TICKET.TICKET_ID));
    }

    private static BookedTicket toTicket(BookingTicketRecord row, List<BookedSession> sessions) {
        return new BookedTicket(row.getZoneId(), row.getSeatId() == null ? OptionalLong.empty() : OptionalLong.of(row.getSeatId()), sessions,
                new TicketPrice(Money.of(row.getBasePrice()), DiscountKind.valueOf(row.getDiscountKind()), Money.of(row.getDiscountAmount())));
    }

    private static Long toNullable(OptionalLong value) {
        return value.isPresent() ? value.getAsLong() : null;
    }

    private static OffsetDateTime toDatabaseTime(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }
}
