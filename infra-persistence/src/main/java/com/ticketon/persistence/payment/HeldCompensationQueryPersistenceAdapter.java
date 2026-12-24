package com.ticketon.persistence.payment;

import static com.ticketon.persistence.jooq.Tables.HELD_COMPENSATION;
import static com.ticketon.persistence.jooq.Tables.ORGANIZER_CANCELLATION;

import com.ticketon.application.payment.port.out.HeldCompensationQueryPort;
import com.ticketon.application.payment.query.HeldCompensationLine;
import java.util.List;
import org.jooq.DSLContext;
import org.springframework.stereotype.Component;

/** 보류한 배상(held_compensation — V48) 중 관리자가 아직 정하지 않은 것을 읽는 어댑터. */
@Component
public class HeldCompensationQueryPersistenceAdapter implements HeldCompensationQueryPort {

    private static final String AWAITING = "AWAITING";

    private final DSLContext dsl;

    public HeldCompensationQueryPersistenceAdapter(DSLContext dsl) {
        this.dsl = dsl;
    }

    @Override
    public List<HeldCompensationLine> awaitingOf(long bookingId) {
        return dsl.select(HELD_COMPENSATION.AMOUNT, ORGANIZER_CANCELLATION.OCCURRED_AT)
                .from(HELD_COMPENSATION)
                .join(ORGANIZER_CANCELLATION).on(ORGANIZER_CANCELLATION.ID.eq(HELD_COMPENSATION.CANCELLATION_ID))
                .where(HELD_COMPENSATION.BOOKING_ID.eq(bookingId))
                .and(ORGANIZER_CANCELLATION.COMPENSATION_DECISION.eq(AWAITING))
                .orderBy(HELD_COMPENSATION.ID)
                .fetch(row -> new HeldCompensationLine(row.value1(), row.value2().toInstant()));
    }
}
