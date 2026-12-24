package com.ticketon.persistence.event;

import static com.ticketon.persistence.jooq.tables.SeatHold.SEAT_HOLD;
import static com.ticketon.persistence.jooq.tables.SeatHoldTicket.SEAT_HOLD_TICKET;
import static com.ticketon.persistence.jooq.tables.Ticket.TICKET;

import com.ticketon.application.event.port.out.EventTicketHistoryPort;
import com.ticketon.domain.booking.SeatHoldStatus;
import com.ticketon.domain.ticket.TicketParentKind;
import org.jooq.DSLContext;
import org.springframework.stereotype.Component;

/** 행사가 위 층의 티켓과 선점을 읽는 곳({@link EventTicketHistoryPort}). */
@Component
public class EventTicketHistoryPersistenceAdapter implements EventTicketHistoryPort {

    private final DSLContext dsl;

    public EventTicketHistoryPersistenceAdapter(DSLContext dsl) {
        this.dsl = dsl;
    }

    @Override
    public boolean hadTicket(long eventId) {
        return dsl.fetchExists(TICKET, TICKET.EVENT_ID.eq(eventId));
    }

    @Override
    public boolean hasLiveInvitation(long eventId) {
        return dsl.fetchExists(TICKET, TICKET.EVENT_ID.eq(eventId).and(TICKET.PARENT_KIND.eq(TicketParentKind.INVITATION.name()))
                .and(TICKET.CANCELLED_AT.isNull()));
    }

    /** 결제 결과를 확인하는 동안에도 선점은 끝나지 않는다. */
    @Override
    public boolean isBeingBooked(long eventId) {
        return dsl.fetchExists(dsl.selectOne()
                .from(SEAT_HOLD)
                .join(SEAT_HOLD_TICKET).on(SEAT_HOLD_TICKET.HOLD_ID.eq(SEAT_HOLD.ID))
                .where(SEAT_HOLD.EVENT_ID.eq(eventId))
                .and(SEAT_HOLD.STATUS.eq(SeatHoldStatus.ACTIVE.name())));
    }
}
