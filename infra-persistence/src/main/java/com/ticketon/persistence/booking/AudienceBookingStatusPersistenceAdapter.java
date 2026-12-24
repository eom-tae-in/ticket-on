package com.ticketon.persistence.booking;

import static com.ticketon.persistence.jooq.Tables.BOOKING;
import static com.ticketon.persistence.jooq.Tables.TICKET;
import static com.ticketon.persistence.jooq.Tables.TICKET_SESSION;

import com.ticketon.application.account.port.out.AudienceBookingStatusPort;
import com.ticketon.application.event.port.out.EventScheduleRepository;
import com.ticketon.domain.booking.BookingPaymentStatus;
import com.ticketon.domain.event.EventSchedule;
import com.ticketon.domain.ticket.TicketParentKind;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.jooq.DSLContext;
import org.springframework.stereotype.Component;

/** 관객의 예매가 탈퇴해도 되는 상태인지. 회차가 끝났는지는 일정(도메인)이 판정한다. */
@Component
public class AudienceBookingStatusPersistenceAdapter implements AudienceBookingStatusPort {

    private final DSLContext dsl;
    private final EventScheduleRepository scheduleRepository;

    public AudienceBookingStatusPersistenceAdapter(DSLContext dsl, EventScheduleRepository scheduleRepository) {
        this.dsl = dsl;
        this.scheduleRepository = scheduleRepository;
    }

    @Override
    public int countUpcomingTickets(long audienceAccountId, Instant now) {
        Map<Long, List<TicketDay>> byEvent = dsl.select(TICKET.EVENT_ID, TICKET.ID, TICKET_SESSION.SESSION_ID)
                .from(TICKET)
                .join(BOOKING).on(BOOKING.ID.eq(TICKET.PARENT_ID).and(TICKET.PARENT_KIND.eq(TicketParentKind.BOOKING.name())))
                .join(TICKET_SESSION).on(TICKET_SESSION.TICKET_ID.eq(TICKET.ID))
                .where(BOOKING.AUDIENCE_ACCOUNT_ID.eq(audienceAccountId))
                .and(TICKET.CANCELLED_AT.isNull())
                .and(TICKET_SESSION.FORFEITED_AT.isNull())
                .fetchGroups(TICKET.EVENT_ID, row -> new TicketDay(row.value2(), row.value3()));
        return byEvent.entrySet().stream().mapToInt(entry -> countUpcoming(entry.getKey(), entry.getValue(), now)).sum();
    }

    @Override
    public boolean hasUnsettledPayment(long audienceAccountId) {
        return dsl.fetchExists(BOOKING, BOOKING.AUDIENCE_ACCOUNT_ID.eq(audienceAccountId)
                .and(BOOKING.STATUS.in(BookingPaymentStatus.AWAITING_PAYMENT.name(), BookingPaymentStatus.NEEDS_CONFIRMATION.name())));
    }

    private int countUpcoming(long eventId, List<TicketDay> days, Instant now) {
        EventSchedule schedule = scheduleRepository.findByEventId(eventId).orElseThrow();
        Set<Long> upcomingSessions = schedule.sessions().stream()
                .filter(session -> !session.isCancelled() && !schedule.timesOf(session).isOver(now))
                .map(session -> session.id().orElseThrow())
                .collect(Collectors.toSet());
        return (int) days.stream().filter(day -> upcomingSessions.contains(day.sessionId())).map(TicketDay::ticketId).distinct().count();
    }

    private record TicketDay(long ticketId, long sessionId) {
    }
}
