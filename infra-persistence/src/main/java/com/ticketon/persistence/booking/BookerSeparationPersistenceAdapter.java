package com.ticketon.persistence.booking;

import static com.ticketon.persistence.jooq.Tables.AUDIENCE_ACCOUNT;
import static com.ticketon.persistence.jooq.Tables.BOOKING;
import static com.ticketon.persistence.jooq.Tables.COUPON_USE;
import static com.ticketon.persistence.jooq.Tables.EVENT_DATE;
import static com.ticketon.persistence.jooq.Tables.QR_REISSUE_REQUEST;
import static com.ticketon.persistence.jooq.Tables.SEAT_HOLD;
import static org.jooq.impl.DSL.exists;
import static org.jooq.impl.DSL.select;
import static org.jooq.impl.DSL.selectOne;

import com.ticketon.application.booking.port.out.BookerSeparationRepository;
import com.ticketon.domain.account.AudienceAccountStatus;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.jooq.DSLContext;
import org.springframework.stereotype.Component;

/** 예매 · 선점 · 쿠폰 사용 · QR 재발행 신청이 관객 대신 빈 계정 줄을 가리키게 바꾼다. */
@Component
public class BookerSeparationPersistenceAdapter implements BookerSeparationRepository {

    private static final String WITHDRAWN = AudienceAccountStatus.WITHDRAWN.name();

    private final DSLContext dsl;

    public BookerSeparationPersistenceAdapter(DSLContext dsl) {
        this.dsl = dsl;
    }

    @Override
    public List<Long> findEventIdsWithLinkedBookers(LocalDate anySessionOnOrBefore) {
        return dsl.selectDistinct(SEAT_HOLD.EVENT_ID)
                .from(SEAT_HOLD)
                .join(AUDIENCE_ACCOUNT).on(AUDIENCE_ACCOUNT.ID.eq(SEAT_HOLD.AUDIENCE_ACCOUNT_ID))
                .where(AUDIENCE_ACCOUNT.STATUS.ne(WITHDRAWN))
                .and(exists(selectOne().from(EVENT_DATE)
                        .where(EVENT_DATE.EVENT_ID.eq(SEAT_HOLD.EVENT_ID))
                        .and(EVENT_DATE.CALENDAR_DATE.le(anySessionOnOrBefore))))
                .orderBy(SEAT_HOLD.EVENT_ID)
                .fetch(SEAT_HOLD.EVENT_ID);
    }

    @Override
    public void separateBookers(long eventId, Instant now) {
        // 예매 건은 모두 선점에서 나오므로 선점의 관객이 전부다
        List<Long> linked = dsl.selectDistinct(SEAT_HOLD.AUDIENCE_ACCOUNT_ID)
                .from(SEAT_HOLD)
                .join(AUDIENCE_ACCOUNT).on(AUDIENCE_ACCOUNT.ID.eq(SEAT_HOLD.AUDIENCE_ACCOUNT_ID))
                .where(SEAT_HOLD.EVENT_ID.eq(eventId))
                .and(AUDIENCE_ACCOUNT.STATUS.ne(WITHDRAWN))
                .fetch(SEAT_HOLD.AUDIENCE_ACCOUNT_ID);
        for (long accountId : linked) {
            replace(eventId, accountId, addEmptyAccount(now.atOffset(ZoneOffset.UTC)));
        }
    }

    private long addEmptyAccount(OffsetDateTime now) {
        return dsl.insertInto(AUDIENCE_ACCOUNT)
                .set(AUDIENCE_ACCOUNT.STATUS, WITHDRAWN)
                .set(AUDIENCE_ACCOUNT.SIGNED_UP_AT, now)
                .set(AUDIENCE_ACCOUNT.WITHDRAWN_AT, now)
                .returningResult(AUDIENCE_ACCOUNT.ID)
                .fetchSingle()
                .value1();
    }

    private void replace(long eventId, long accountId, long emptyAccountId) {
        dsl.update(COUPON_USE).set(COUPON_USE.AUDIENCE_ACCOUNT_ID, emptyAccountId)
                .where(COUPON_USE.AUDIENCE_ACCOUNT_ID.eq(accountId))
                .and(COUPON_USE.BOOKING_ID.in(select(BOOKING.ID).from(BOOKING).where(BOOKING.EVENT_ID.eq(eventId))))
                .execute();
        dsl.update(QR_REISSUE_REQUEST).set(QR_REISSUE_REQUEST.AUDIENCE_ACCOUNT_ID, emptyAccountId)
                .where(QR_REISSUE_REQUEST.EVENT_ID.eq(eventId))
                .and(QR_REISSUE_REQUEST.AUDIENCE_ACCOUNT_ID.eq(accountId))
                .execute();
        dsl.update(BOOKING).set(BOOKING.AUDIENCE_ACCOUNT_ID, emptyAccountId)
                .where(BOOKING.EVENT_ID.eq(eventId))
                .and(BOOKING.AUDIENCE_ACCOUNT_ID.eq(accountId))
                .execute();
        dsl.update(SEAT_HOLD).set(SEAT_HOLD.AUDIENCE_ACCOUNT_ID, emptyAccountId)
                .where(SEAT_HOLD.EVENT_ID.eq(eventId))
                .and(SEAT_HOLD.AUDIENCE_ACCOUNT_ID.eq(accountId))
                .execute();
    }
}
