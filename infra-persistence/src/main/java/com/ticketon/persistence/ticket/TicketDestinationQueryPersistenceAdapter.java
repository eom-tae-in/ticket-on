package com.ticketon.persistence.ticket;

import static com.ticketon.persistence.jooq.Tables.EVENT_BLOCK;
import static com.ticketon.persistence.jooq.Tables.EVENT_DATE;
import static com.ticketon.persistence.jooq.Tables.EVENT_SEAT;
import static com.ticketon.persistence.jooq.Tables.EVENT_SESSION;
import static com.ticketon.persistence.jooq.Tables.EVENT_ZONE;
import static com.ticketon.persistence.jooq.Tables.TICKET;
import static com.ticketon.persistence.jooq.Tables.TICKET_SESSION;

import com.ticketon.application.ticket.port.out.TicketDestinationQueryPort;
import com.ticketon.application.ticket.query.TicketDestination;
import com.ticketon.application.ticket.query.TicketDestination.Session;
import com.ticketon.domain.event.BlockName;
import com.ticketon.domain.event.SeatLabel;
import com.ticketon.domain.event.SeatNumber;
import com.ticketon.domain.event.ZoneName;
import com.ticketon.persistence.jooq.tables.EventBlock;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.Record;
import org.jooq.impl.DSL;
import org.springframework.stereotype.Component;

/** 티켓이 가리키는 자리와 회차 조회 어댑터 — 지운 시각(deleted_at)이 있는 구역 · 블록 · 좌석 · 회차도 읽는다. */
@Component
public class TicketDestinationQueryPersistenceAdapter implements TicketDestinationQueryPort {

    /** 도면의 지금 블록 수. 지운 블록의 좌석이면 그 블록도 센다 — 표기에 블록 이름이 필요하다. */
    private static final Field<Integer> BLOCK_COUNT = blockCount();

    private final DSLContext dsl;

    public TicketDestinationQueryPersistenceAdapter(DSLContext dsl) {
        this.dsl = dsl;
    }

    @Override
    public Map<Long, TicketDestination> findByTicketIds(List<Long> ticketIds) {
        Map<Long, List<Session>> sessions = dsl
                .select(TICKET_SESSION.TICKET_ID, EVENT_SESSION.ID, EVENT_DATE.CALENDAR_DATE, EVENT_SESSION.START_TIME, EVENT_SESSION.END_TIME,
                        EVENT_SESSION.CANCELLED_AT)
                .from(TICKET_SESSION)
                .join(EVENT_SESSION).on(EVENT_SESSION.ID.eq(TICKET_SESSION.SESSION_ID))
                .join(EVENT_DATE).on(EVENT_DATE.ID.eq(EVENT_SESSION.DATE_ID))
                .where(TICKET_SESSION.TICKET_ID.in(ticketIds))
                .orderBy(TICKET_SESSION.TICKET_ID, EVENT_DATE.CALENDAR_DATE, EVENT_SESSION.START_TIME)
                .fetchGroups(TICKET_SESSION.TICKET_ID, row -> new Session(row.get(EVENT_SESSION.ID), row.get(EVENT_DATE.CALENDAR_DATE),
                        row.get(EVENT_SESSION.START_TIME), row.get(EVENT_SESSION.END_TIME), row.get(EVENT_SESSION.CANCELLED_AT) != null));
        return dsl.select(TICKET.ID, EVENT_ZONE.NAME, EVENT_BLOCK.NAME, EVENT_SEAT.SEAT_ROW, EVENT_SEAT.SEAT_NUMBER, BLOCK_COUNT)
                .from(TICKET)
                .join(EVENT_ZONE).on(EVENT_ZONE.ID.eq(TICKET.ZONE_ID))
                .leftJoin(EVENT_SEAT).on(EVENT_SEAT.ID.eq(TICKET.SEAT_ID))
                .leftJoin(EVENT_BLOCK).on(EVENT_BLOCK.ID.eq(EVENT_SEAT.BLOCK_ID))
                .where(TICKET.ID.in(ticketIds))
                .stream()
                .map(row -> new TicketDestination(row.get(TICKET.ID), ZoneName.of(row.get(EVENT_ZONE.NAME)), seatLabelOf(row),
                        sessions.get(row.get(TICKET.ID))))
                .collect(Collectors.toMap(TicketDestination::ticketId, destination -> destination));
    }

    private static Optional<SeatLabel> seatLabelOf(Record row) {
        return Optional.ofNullable(row.get(EVENT_BLOCK.NAME)).map(blockName -> SeatLabel.of(BlockName.of(blockName),
                SeatNumber.of(row.get(EVENT_SEAT.SEAT_ROW), row.get(EVENT_SEAT.SEAT_NUMBER)), row.get(BLOCK_COUNT)));
    }

    private static Field<Integer> blockCount() {
        EventBlock counted = EVENT_BLOCK.as("counted_block");
        return DSL.field(DSL.selectCount().from(counted)
                .where(counted.EVENT_ID.eq(TICKET.EVENT_ID))
                .and(counted.DELETED_AT.isNull().or(counted.ID.eq(EVENT_BLOCK.ID)))).as("block_count");
    }
}
