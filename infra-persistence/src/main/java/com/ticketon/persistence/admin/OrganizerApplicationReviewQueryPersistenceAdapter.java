package com.ticketon.persistence.admin;

import static com.ticketon.persistence.jooq.Tables.EVENT;
import static com.ticketon.persistence.jooq.Tables.EVENT_DATE;
import static com.ticketon.persistence.jooq.Tables.ORGANIZER;
import static com.ticketon.persistence.jooq.Tables.ORGANIZER_CANCELLATION;
import static com.ticketon.persistence.jooq.Tables.ORGANIZER_SUSPENSION;
import static com.ticketon.persistence.jooq.Tables.STAFF_ACCOUNT;
import static com.ticketon.persistence.jooq.Tables.STAFF_MEMBERSHIP;

import com.ticketon.application.admin.port.out.OrganizerApplicationReviewQueryPort;
import com.ticketon.application.admin.query.OrganizerApplicant;
import com.ticketon.application.admin.query.ReopeningHistory;
import com.ticketon.application.admin.query.SimilarClosedOrganizer;
import com.ticketon.domain.event.EventStatus;
import com.ticketon.domain.organizer.OrganizerName;
import com.ticketon.domain.organizer.OrganizerStatus;
import com.ticketon.domain.organizer.StaffRole;
import java.util.List;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.impl.DSL;
import org.springframework.stereotype.Component;

/**
 * 주최자 심사 화면 조회 어댑터 — 신청한 사람을 운영진 계정 표(staff_account)에서 읽고, 주최자 표(organizer)와 소속 표(staff_membership, V8)에서 같은 소유자 또는 같은 단체명의
 * 닫힌 주최자를 찾는다. 도메인 객체를 만들지 않는다.
 * <p>
 * 같은 소유자는 신청한 사람에게 그 주최자의 소유자 소속이 한 줄이라도 있는지(끝난 소속 포함)로 본다 — 닫히면 운영진이 전원 빠져 소속이 모두
 * 끝나 있다. 같은 단체명은 저장된 주최자명과 신청한 이름이 글자 그대로 같은지로 본다(둘 다 앞뒤 공백을 걷고 NFC로 맞춘 값).
 */
@Component
public class OrganizerApplicationReviewQueryPersistenceAdapter implements OrganizerApplicationReviewQueryPort {

    private final DSLContext dsl;

    public OrganizerApplicationReviewQueryPersistenceAdapter(DSLContext dsl) {
        this.dsl = dsl;
    }

    @Override
    public List<SimilarClosedOrganizer> similarClosedOrganizers(long applicantStaffAccountId, OrganizerName name) {
        Condition ownedByApplicant = DSL.exists(DSL.selectOne()
                .from(STAFF_MEMBERSHIP)
                .where(STAFF_MEMBERSHIP.ORGANIZER_ID.eq(ORGANIZER.ID))
                .and(STAFF_MEMBERSHIP.STAFF_ACCOUNT_ID.eq(applicantStaffAccountId))
                .and(STAFF_MEMBERSHIP.ROLE.eq(StaffRole.OWNER.name())));
        Condition sameName = ORGANIZER.NAME.eq(name.value());
        return dsl.select(ORGANIZER.ID, ORGANIZER.NAME, DSL.field(ownedByApplicant), DSL.field(sameName))
                .from(ORGANIZER)
                .where(ORGANIZER.STATUS.eq(OrganizerStatus.CLOSED.name()))
                .and(ownedByApplicant.or(sameName))
                .orderBy(ORGANIZER.ID)
                .fetch(row -> new SimilarClosedOrganizer(row.value1(), row.value2(), row.value3(), row.value4()));
    }

    @Override
    public ReopeningHistory reopeningHistory(long organizerId, long applicantStaffAccountId) {
        Condition startedEvent = EVENT.ORGANIZER_ID.eq(ORGANIZER.ID)
                .and(EVENT.STATUS.ne(EventStatus.DRAFT.name()))
                .and(EVENT.DELETED_AT.isNull())
                .and(EVENT.PLAN_DRAFT_OF.isNull());
        Condition lastOwner = DSL.exists(DSL.selectOne()
                .from(STAFF_MEMBERSHIP)
                .where(STAFF_MEMBERSHIP.ORGANIZER_ID.eq(ORGANIZER.ID))
                .and(STAFF_MEMBERSHIP.STAFF_ACCOUNT_ID.eq(applicantStaffAccountId))
                .and(STAFF_MEMBERSHIP.ROLE.eq(StaffRole.OWNER.name()))
                .and(STAFF_MEMBERSHIP.ENDED_AT.eq(ORGANIZER.CLOSED_AT)));
        return dsl.select(ORGANIZER.NAME, ORGANIZER.CLOSED_AT, DSL.field(lastOwner),
                        DSL.field(DSL.selectCount().from(EVENT).where(startedEvent)),
                        DSL.field(DSL.select(DSL.max(EVENT_DATE.CALENDAR_DATE)).from(EVENT)
                                .join(EVENT_DATE).on(EVENT_DATE.EVENT_ID.eq(EVENT.ID)).where(startedEvent)),
                        DSL.field(DSL.selectCount().from(ORGANIZER_CANCELLATION)
                                .join(EVENT).on(EVENT.ID.eq(ORGANIZER_CANCELLATION.EVENT_ID)).where(startedEvent)),
                        DSL.field(DSL.selectCount().from(ORGANIZER_SUSPENSION)
                                .where(ORGANIZER_SUSPENSION.ORGANIZER_ID.eq(ORGANIZER.ID))))
                .from(ORGANIZER)
                .where(ORGANIZER.ID.eq(organizerId))
                .fetchSingle(row -> new ReopeningHistory(row.value1(),
                        row.value2() == null ? null : row.value2().toInstant(), row.value3(), row.value4(), row.value5(),
                        row.value6(), row.value7()));
    }

    @Override
    public OrganizerApplicant applicant(long applicantStaffAccountId) {
        return dsl.select(STAFF_ACCOUNT.NICKNAME, STAFF_ACCOUNT.SIGNED_UP_AT)
                .from(STAFF_ACCOUNT)
                .where(STAFF_ACCOUNT.ID.eq(applicantStaffAccountId))
                .fetchSingle(row -> new OrganizerApplicant(row.value1(), row.value2().toInstant()));
    }
}
