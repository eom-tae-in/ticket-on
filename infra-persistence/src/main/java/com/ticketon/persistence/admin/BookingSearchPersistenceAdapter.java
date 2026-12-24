package com.ticketon.persistence.admin;

import static com.ticketon.persistence.jooq.Tables.AUDIENCE_ACCOUNT;
import static com.ticketon.persistence.jooq.Tables.BOOKING;
import static com.ticketon.persistence.jooq.Tables.EVENT;
import static com.ticketon.persistence.jooq.Tables.EVENT_DATE;
import static com.ticketon.persistence.jooq.Tables.EVENT_SESSION;
import static com.ticketon.persistence.jooq.Tables.TICKET;
import static com.ticketon.persistence.jooq.Tables.TICKET_SESSION;
import static org.jooq.impl.DSL.count;
import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.lower;
import static org.jooq.impl.DSL.min;
import static org.jooq.impl.DSL.select;
import static org.jooq.impl.DSL.val;

import com.ticketon.application.admin.port.out.BookingSearchPort;
import com.ticketon.application.admin.query.FoundBooking;
import com.ticketon.domain.account.EmailAddress;
import com.ticketon.domain.booking.BookingNumber;
import com.ticketon.domain.booking.BookingPaymentStatus;
import com.ticketon.domain.ticket.TicketParentKind;
import java.time.LocalDate;
import java.util.List;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.springframework.stereotype.Component;

/** 예매 찾기({@link BookingSearchPort}). */
@Component
class BookingSearchPersistenceAdapter implements BookingSearchPort {

    private final DSLContext dsl;

    BookingSearchPersistenceAdapter(DSLContext dsl) {
        this.dsl = dsl;
    }

    @Override
    public List<FoundBooking> findByNumberEndingWith(String lastDigits, int limit) {
        return find(BOOKING.BOOKING_NUMBER.endsWith(lastDigits), limit);
    }

    @Override
    public List<FoundBooking> findByAudienceEmail(EmailAddress email, int limit) {
        return find(AUDIENCE_ACCOUNT.EMAIL_LOWERCASE.eq(lower(val(email.value()))), limit);
    }

    private List<FoundBooking> find(Condition condition, int limit) {
        Condition ofBooking = TICKET.PARENT_KIND.eq(TicketParentKind.BOOKING.name()).and(TICKET.PARENT_ID.eq(BOOKING.ID));
        Field<Integer> tickets = field(select(count()).from(TICKET).where(ofBooking));
        Field<Integer> liveTickets = field(select(count()).from(TICKET).where(ofBooking).and(TICKET.CANCELLED_AT.isNull()));
        Field<LocalDate> firstDate = field(select(min(EVENT_DATE.CALENDAR_DATE))
                .from(TICKET)
                .join(TICKET_SESSION).on(TICKET_SESSION.TICKET_ID.eq(TICKET.ID))
                .join(EVENT_SESSION).on(EVENT_SESSION.ID.eq(TICKET_SESSION.SESSION_ID))
                .join(EVENT_DATE).on(EVENT_DATE.ID.eq(EVENT_SESSION.DATE_ID))
                .where(ofBooking));
        return dsl.select(BOOKING.ID, BOOKING.BOOKING_NUMBER, EVENT.TITLE, AUDIENCE_ACCOUNT.EMAIL, firstDate, tickets, liveTickets,
                        BOOKING.PAID_AT)
                .from(BOOKING)
                .join(EVENT).on(EVENT.ID.eq(BOOKING.EVENT_ID))
                .join(AUDIENCE_ACCOUNT).on(AUDIENCE_ACCOUNT.ID.eq(BOOKING.AUDIENCE_ACCOUNT_ID))
                .where(condition)
                .and(BOOKING.STATUS.eq(BookingPaymentStatus.PAID.name()))
                .and(BOOKING.CHANGED_BOOKING_ID.isNull())
                .orderBy(BOOKING.PAID_AT.desc(), BOOKING.ID.desc())
                .limit(limit)
                .fetch(row -> new FoundBooking(row.value1(), new BookingNumber(row.value2()), row.value3(), row.value4(), row.value5(),
                        row.value6(), row.value7(), row.value8().toInstant()));
    }
}
