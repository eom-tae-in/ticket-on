package com.ticketon.persistence.event;

import static com.ticketon.persistence.jooq.tables.Booking.BOOKING;
import static com.ticketon.persistence.jooq.tables.EventSeat.EVENT_SEAT;
import static com.ticketon.persistence.jooq.tables.Ticket.TICKET;

import com.ticketon.application.event.port.out.EventAudiencePort;
import com.ticketon.domain.ticket.TicketParentKind;
import java.util.List;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.springframework.stereotype.Component;

/** 행사가 위 층의 예매자를 읽는 곳({@link EventAudiencePort}). */
@Component
public class EventAudiencePersistenceAdapter implements EventAudiencePort {

    private final DSLContext dsl;

    public EventAudiencePersistenceAdapter(DSLContext dsl) {
        this.dsl = dsl;
    }

    @Override
    public List<Long> findAudienceWithTickets(long eventId) {
        return dsl.selectDistinct(BOOKING.AUDIENCE_ACCOUNT_ID)
                .from(TICKET)
                .join(BOOKING).on(BOOKING.ID.eq(TICKET.PARENT_ID))
                .where(isValidBookingTicketOf(eventId))
                .orderBy(BOOKING.AUDIENCE_ACCOUNT_ID)
                .fetch(BOOKING.AUDIENCE_ACCOUNT_ID);
    }

    @Override
    public boolean hasSoldSeat(long eventId, long blockId) {
        return dsl.fetchExists(dsl.selectOne()
                .from(TICKET)
                .join(EVENT_SEAT).on(EVENT_SEAT.ID.eq(TICKET.SEAT_ID))
                .where(isValidBookingTicketOf(eventId))
                .and(EVENT_SEAT.BLOCK_ID.eq(blockId)));
    }

    private static Condition isValidBookingTicketOf(long eventId) {
        return TICKET.EVENT_ID.eq(eventId)
                .and(TICKET.PARENT_KIND.eq(TicketParentKind.BOOKING.name()))
                .and(TICKET.CANCELLED_AT.isNull());
    }
}
