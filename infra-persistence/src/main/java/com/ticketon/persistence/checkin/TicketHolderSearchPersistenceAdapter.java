package com.ticketon.persistence.checkin;

import static com.ticketon.persistence.jooq.Tables.AUDIENCE_ACCOUNT;
import static com.ticketon.persistence.jooq.Tables.BOOKING;
import static com.ticketon.persistence.jooq.Tables.INVITATION;
import static com.ticketon.persistence.jooq.Tables.TICKET;
import static org.jooq.impl.DSL.coalesce;
import static org.jooq.impl.DSL.lower;
import static org.jooq.impl.DSL.replace;

import com.ticketon.application.checkin.port.out.TicketHolderSearch;
import com.ticketon.domain.account.PhoneNumber;
import com.ticketon.domain.ticket.TicketParentKind;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.Record;
import org.jooq.SelectConditionStep;
import org.jooq.SelectField;
import org.springframework.stereotype.Component;

/** 표를 가진 사람 찾기 — 예매한 관객의 계정과 초대권에 적은 받는 사람에서 찾는다. */
@Component
public class TicketHolderSearchPersistenceAdapter implements TicketHolderSearch {

    /** 티켓의 부모는 하나라 둘 가운데 하나만 있다. */
    private static final Field<String> HOLDER_NAME = coalesce(AUDIENCE_ACCOUNT.NAME, INVITATION.RECIPIENT);
    private static final Field<String> HOLDER_PHONE_NUMBER = coalesce(AUDIENCE_ACCOUNT.PHONE_NUMBER, INVITATION.PHONE_NUMBER);

    private final DSLContext dsl;

    public TicketHolderSearchPersistenceAdapter(DSLContext dsl) {
        this.dsl = dsl;
    }

    @Override
    public Set<PhoneNumber> findPhoneNumbers(long eventId, String name, String lastFourDigits) {
        return liveTicketsOf(eventId, HOLDER_PHONE_NUMBER)
                .and(lower(replace(HOLDER_NAME, " ", "")).eq(name.replace(" ", "").toLowerCase(Locale.ROOT)))
                .and(HOLDER_PHONE_NUMBER.endsWith(lastFourDigits))
                .fetchSet(row -> new PhoneNumber(row.get(HOLDER_PHONE_NUMBER)));
    }

    @Override
    public List<Long> findTicketIds(long eventId, PhoneNumber phoneNumber) {
        return liveTicketsOf(eventId, TICKET.ID)
                .and(HOLDER_PHONE_NUMBER.eq(phoneNumber.digits()))
                .orderBy(TICKET.PARENT_KIND, TICKET.PARENT_ID, TICKET.SEQUENCE)
                .fetch(TICKET.ID);
    }

    /** 취소되지 않은 티켓과 그것을 가진 사람. */
    private SelectConditionStep<Record> liveTicketsOf(long eventId, SelectField<?> field) {
        return dsl.select(List.of(field))
                .from(TICKET)
                .leftJoin(BOOKING).on(isParent(TicketParentKind.BOOKING, BOOKING.ID))
                .leftJoin(AUDIENCE_ACCOUNT).on(AUDIENCE_ACCOUNT.ID.eq(BOOKING.AUDIENCE_ACCOUNT_ID))
                .leftJoin(INVITATION).on(isParent(TicketParentKind.INVITATION, INVITATION.ID))
                .where(TICKET.EVENT_ID.eq(eventId))
                .and(TICKET.CANCELLED_AT.isNull());
    }

    private static Condition isParent(TicketParentKind kind, Field<Long> id) {
        return TICKET.PARENT_KIND.eq(kind.name()).and(TICKET.PARENT_ID.eq(id));
    }
}
