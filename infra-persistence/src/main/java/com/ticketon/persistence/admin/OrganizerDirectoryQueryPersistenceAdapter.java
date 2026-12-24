package com.ticketon.persistence.admin;

import static com.ticketon.persistence.jooq.Tables.EVENT;
import static com.ticketon.persistence.jooq.Tables.EVENT_REPORT;
import static com.ticketon.persistence.jooq.Tables.ORGANIZER;
import static com.ticketon.persistence.jooq.Tables.ORGANIZER_APPLICATION;
import static com.ticketon.persistence.jooq.Tables.ORGANIZER_CANCELLATION;
import static com.ticketon.persistence.jooq.Tables.ORGANIZER_CANCELLATION_SESSION;
import static com.ticketon.persistence.jooq.Tables.ORGANIZER_NAME_CHANGE;
import static com.ticketon.persistence.jooq.Tables.ORGANIZER_RECEIVABLE;
import static com.ticketon.persistence.jooq.Tables.ORGANIZER_SUSPENSION;
import static com.ticketon.persistence.jooq.Tables.OWNERSHIP_CHANGE;
import static com.ticketon.persistence.jooq.Tables.STAFF_ACCOUNT;
import static com.ticketon.persistence.jooq.Tables.STAFF_MEMBERSHIP;
import static com.ticketon.persistence.jooq.Tables.STAFF_OPERATION_RECORD;
import static org.jooq.impl.DSL.count;
import static org.jooq.impl.DSL.exists;
import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.lower;
import static org.jooq.impl.DSL.noCondition;
import static org.jooq.impl.DSL.notExists;
import static org.jooq.impl.DSL.select;
import static org.jooq.impl.DSL.selectOne;
import static org.jooq.impl.DSL.sum;
import static org.jooq.impl.DSL.val;

import com.ticketon.application.admin.port.out.OrganizerContactQueryPort;
import com.ticketon.application.admin.port.out.OrganizerDirectoryQueryPort;
import com.ticketon.application.admin.query.ListedOrganizer;
import com.ticketon.application.admin.query.OrganizerContact;
import com.ticketon.application.admin.query.OrganizerDirectoryFilter;
import com.ticketon.application.admin.query.OrganizerDirectoryPage;
import com.ticketon.application.admin.query.OrganizerDossier;
import com.ticketon.application.admin.query.OrganizerDossier.Cancellation;
import com.ticketon.application.admin.query.OrganizerDossier.HeldEvent;
import com.ticketon.application.admin.query.OrganizerDossier.Member;
import com.ticketon.application.admin.query.OrganizerDossier.NameChange;
import com.ticketon.application.admin.query.OrganizerDossier.Operation;
import com.ticketon.application.admin.query.OrganizerDossier.OwnerChange;
import com.ticketon.application.admin.query.OrganizerDossier.Receivable;
import com.ticketon.domain.event.EventStatus;
import com.ticketon.domain.eventchange.CancellationCause;
import com.ticketon.domain.eventchange.CancellationInitiator;
import com.ticketon.domain.organizer.BusinessStatus;
import com.ticketon.domain.organizer.OrganizerApplicationStatus;
import com.ticketon.domain.organizer.OrganizerLogo;
import com.ticketon.domain.organizer.OrganizerStatus;
import com.ticketon.domain.organizer.OrganizerType;
import com.ticketon.domain.organizer.OwnershipChangeMethod;
import com.ticketon.domain.organizer.StaffRole;
import com.ticketon.domain.organizer.SuspensionStage;
import com.ticketon.domain.ticket.TicketCancellationReason;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.Record;
import org.jooq.SelectJoinStep;
import org.springframework.stereotype.Component;

/** 관리자 주최자 목록과 상세({@link OrganizerDirectoryQueryPort}), 확인해 둔 연락처({@link OrganizerContactQueryPort}). */
@Component
class OrganizerDirectoryQueryPersistenceAdapter implements OrganizerDirectoryQueryPort, OrganizerContactQueryPort {

    private static final List<String> ONGOING = List.of(EventStatus.AWAITING_OPEN.name(), EventStatus.ON_SALE.name(),
            EventStatus.SALES_PAUSED.name(), EventStatus.SALES_CLOSED.name());

    private static final Condition OWNER = STAFF_MEMBERSHIP.ORGANIZER_ID.eq(ORGANIZER.ID).and(STAFF_MEMBERSHIP.ROLE.eq(StaffRole.OWNER.name()))
            .and(STAFF_MEMBERSHIP.ENDED_AT.isNull());
    private static final Condition SUSPENDED = ORGANIZER_SUSPENSION.ORGANIZER_ID.eq(ORGANIZER.ID).and(ORGANIZER_SUSPENSION.ENDED_AT.isNull());
    private static final Condition OPEN_RECEIVABLE = ORGANIZER_RECEIVABLE.ORGANIZER_ID.eq(ORGANIZER.ID).and(ORGANIZER_RECEIVABLE.STATUS.eq("OPEN"));

    private static final Field<String> OWNER_EMAIL = field(select(STAFF_ACCOUNT.EMAIL).from(STAFF_MEMBERSHIP)
            .join(STAFF_ACCOUNT).on(STAFF_ACCOUNT.ID.eq(STAFF_MEMBERSHIP.STAFF_ACCOUNT_ID)).where(OWNER)).as("owner_email");
    private static final Field<String> SUSPENSION_STAGE = field(select(ORGANIZER_SUSPENSION.STAGE).from(ORGANIZER_SUSPENSION).where(SUSPENDED))
            .as("suspension_stage");
    private static final Field<Integer> ONGOING_EVENTS = field(select(count()).from(EVENT)
            .where(EVENT.ORGANIZER_ID.eq(ORGANIZER.ID)).and(EVENT.STATUS.in(ONGOING)).and(EVENT.DELETED_AT.isNull())).as("ongoing_events");
    private static final Field<Integer> CANCELLED_EVENTS = cancellations(ORGANIZER_CANCELLATION.REASON.eq(
            TicketCancellationReason.EVENT_CANCELLED.name())).as("cancelled_events");
    private static final Field<Integer> CANCELLED_SESSIONS = cancellations(ORGANIZER_CANCELLATION.REASON.ne(
            TicketCancellationReason.EVENT_CANCELLED.name())).as("cancelled_sessions");
    private static final Field<BigDecimal> RECEIVABLE = field(select(sum(ORGANIZER_RECEIVABLE.AMOUNT)).from(ORGANIZER_RECEIVABLE)
            .where(OPEN_RECEIVABLE)).as("receivable");

    private final DSLContext dsl;

    OrganizerDirectoryQueryPersistenceAdapter(DSLContext dsl) {
        this.dsl = dsl;
    }

    private static Field<Integer> cancellations(Condition condition) {
        return field(select(count()).from(ORGANIZER_CANCELLATION).join(EVENT).on(EVENT.ID.eq(ORGANIZER_CANCELLATION.EVENT_ID))
                .where(EVENT.ORGANIZER_ID.eq(ORGANIZER.ID)).and(condition));
    }

    @Override
    public OrganizerDirectoryPage find(OrganizerDirectoryFilter filter, String keyword, int offset, int limit) {
        Map<OrganizerDirectoryFilter, Integer> counts = new EnumMap<>(OrganizerDirectoryFilter.class);
        for (OrganizerDirectoryFilter each : OrganizerDirectoryFilter.values()) {
            counts.put(each, dsl.fetchCount(ORGANIZER, matching(each)));
        }
        Condition listed = matching(filter).and(keyword == null ? noCondition() : ORGANIZER.NAME.containsIgnoreCase(keyword)
                .or(exists(selectOne().from(STAFF_MEMBERSHIP).join(STAFF_ACCOUNT).on(STAFF_ACCOUNT.ID.eq(STAFF_MEMBERSHIP.STAFF_ACCOUNT_ID))
                        .where(OWNER).and(STAFF_ACCOUNT.EMAIL_LOWERCASE.eq(lower(val(keyword)))))));
        return new OrganizerDirectoryPage(selectListed().where(listed).orderBy(ORGANIZER.ID.desc()).limit(limit).offset(offset)
                .fetch(OrganizerDirectoryQueryPersistenceAdapter::toListed), dsl.fetchCount(ORGANIZER, listed), counts);
    }

    private static Condition matching(OrganizerDirectoryFilter filter) {
        return switch (filter) {
            case ALL -> ORGANIZER.STATUS.ne(OrganizerStatus.UNDER_REVIEW.name());
            case ACTIVE -> ORGANIZER.STATUS.eq(OrganizerStatus.ACTIVE.name())
                    .and(notExists(selectOne().from(ORGANIZER_SUSPENSION).where(SUSPENDED)));
            case SUSPENDED -> ORGANIZER.STATUS.in(OrganizerStatus.ACTIVE.name(), OrganizerStatus.PERMANENTLY_SUSPENDED.name())
                    .and(exists(selectOne().from(ORGANIZER_SUSPENSION).where(SUSPENDED)));
            case CLOSED -> ORGANIZER.STATUS.eq(OrganizerStatus.CLOSED.name());
            case WITH_RECEIVABLE -> exists(selectOne().from(ORGANIZER_RECEIVABLE).where(OPEN_RECEIVABLE));
        };
    }

    private SelectJoinStep<? extends Record> selectListed() {
        return dsl.select(ORGANIZER.fields())
                .select(OWNER_EMAIL, SUSPENSION_STAGE, ONGOING_EVENTS, CANCELLED_SESSIONS, CANCELLED_EVENTS, RECEIVABLE)
                .from(ORGANIZER);
    }

    /** 승인할 때 사업자 정보와 함께 적는다. 적힌 것이 없으면 공개할 사업자 정보도 없다. */
    private static BusinessStatus businessStatusOf(String stored) {
        return stored == null ? BusinessStatus.NON_BUSINESS : BusinessStatus.valueOf(stored);
    }

    private static ListedOrganizer toListed(Record row) {
        String stage = row.get(SUSPENSION_STAGE);
        BigDecimal receivable = row.get(RECEIVABLE);
        return new ListedOrganizer(row.get(ORGANIZER.ID), row.get(ORGANIZER.NAME), row.get(OWNER_EMAIL),
                businessStatusOf(row.get(ORGANIZER.BUSINESS_STATUS)), OrganizerStatus.valueOf(row.get(ORGANIZER.STATUS)),
                stage == null ? null : SuspensionStage.valueOf(stage), row.get(ONGOING_EVENTS), row.get(CANCELLED_SESSIONS),
                row.get(CANCELLED_EVENTS), receivable == null ? 0 : receivable.longValueExact());
    }

    @Override
    public Optional<OrganizerDossier> findDossier(long organizerId, int recentOperations) {
        return selectListed().where(ORGANIZER.ID.eq(organizerId)).and(matching(OrganizerDirectoryFilter.ALL)).fetchOptional(row -> {
            var application = dsl.select(ORGANIZER_APPLICATION.ORGANIZER_TYPE, ORGANIZER_APPLICATION.REVIEWED_AT)
                    .from(ORGANIZER_APPLICATION)
                    .where(approved(organizerId))
                    .orderBy(ORGANIZER_APPLICATION.ID)
                    .limit(1)
                    .fetchOptional();
            return new OrganizerDossier(toListed(row), application.map(found -> OrganizerType.valueOf(found.value1())).orElse(null),
                    application.map(found -> found.value2().toInstant()).orElse(null), instantOf(row.get(ORGANIZER.CLOSED_AT)),
                    row.get(ORGANIZER.INTRODUCTION),
                    row.get(ORGANIZER.LOGO_FILE_KEY) == null ? null : new OrganizerLogo(row.get(ORGANIZER.LOGO_FILE_KEY)),
                    dsl.fetchCount(EVENT_REPORT.join(EVENT).on(EVENT.ID.eq(EVENT_REPORT.EVENT_ID)), EVENT.ORGANIZER_ID.eq(organizerId)),
                    membersOf(organizerId), eventsOf(organizerId), cancellationsOf(organizerId), ownershipChangesOf(organizerId),
                    nameChangesOf(organizerId), receivablesOf(organizerId), operationsOf(organizerId, recentOperations));
        });
    }

    private static Condition approved(long organizerId) {
        return ORGANIZER_APPLICATION.ORGANIZER_ID.eq(organizerId).and(ORGANIZER_APPLICATION.STATUS.eq(OrganizerApplicationStatus.APPROVED.name()));
    }

    private List<Member> membersOf(long organizerId) {
        return dsl.select(STAFF_ACCOUNT.ID, STAFF_ACCOUNT.NICKNAME, STAFF_ACCOUNT.EMAIL, STAFF_MEMBERSHIP.ROLE, STAFF_MEMBERSHIP.STARTED_AT,
                        STAFF_MEMBERSHIP.ENDED_AT)
                .from(STAFF_MEMBERSHIP)
                .join(STAFF_ACCOUNT).on(STAFF_ACCOUNT.ID.eq(STAFF_MEMBERSHIP.STAFF_ACCOUNT_ID))
                .where(STAFF_MEMBERSHIP.ORGANIZER_ID.eq(organizerId))
                .orderBy(STAFF_MEMBERSHIP.ENDED_AT.desc().nullsFirst(), STAFF_MEMBERSHIP.ROLE.desc(), STAFF_MEMBERSHIP.ID)
                .fetch(row -> new Member(row.value1(), row.value2(), row.value3(), StaffRole.valueOf(row.value4()), row.value5().toInstant(),
                        instantOf(row.value6())));
    }

    private List<HeldEvent> eventsOf(long organizerId) {
        Field<LocalDate> firstDate = EventDates.first();
        Field<LocalDate> lastDate = EventDates.last();
        return dsl.select(EVENT.ID, EVENT.TITLE, EVENT.STATUS, firstDate, lastDate)
                .from(EVENT)
                .where(EVENT.ORGANIZER_ID.eq(organizerId))
                .and(EVENT.DELETED_AT.isNull())
                .and(EVENT.PLAN_DRAFT_OF.isNull())
                .orderBy(EVENT.ID.desc())
                .fetch(row -> new HeldEvent(row.value1(), row.value2(), EventStatus.valueOf(row.value3()), row.value4(), row.value5()));
    }

    private List<Cancellation> cancellationsOf(long organizerId) {
        Field<Integer> sessions = field(select(count()).from(ORGANIZER_CANCELLATION_SESSION)
                .where(ORGANIZER_CANCELLATION_SESSION.CANCELLATION_ID.eq(ORGANIZER_CANCELLATION.ID)));
        return dsl.select(EVENT.ID, EVENT.TITLE, ORGANIZER_CANCELLATION.REASON, ORGANIZER_CANCELLATION.CAUSE, ORGANIZER_CANCELLATION.INITIATOR,
                        sessions, ORGANIZER_CANCELLATION.OCCURRED_AT)
                .from(ORGANIZER_CANCELLATION)
                .join(EVENT).on(EVENT.ID.eq(ORGANIZER_CANCELLATION.EVENT_ID))
                .where(EVENT.ORGANIZER_ID.eq(organizerId))
                .orderBy(ORGANIZER_CANCELLATION.ID.desc())
                .fetch(row -> new Cancellation(row.value1(), row.value2(), TicketCancellationReason.valueOf(row.value3()),
                        CancellationCause.valueOf(row.value4()) == CancellationCause.FORCE_MAJEURE,
                        CancellationInitiator.valueOf(row.value5()) == CancellationInitiator.ADMIN, row.value6(), row.value7().toInstant()));
    }

    private List<OwnerChange> ownershipChangesOf(long organizerId) {
        var previous = STAFF_ACCOUNT.as("previous");
        var next = STAFF_ACCOUNT.as("next");
        return dsl.select(previous.NICKNAME, next.NICKNAME, OWNERSHIP_CHANGE.METHOD, OWNERSHIP_CHANGE.CHANGED_AT)
                .from(OWNERSHIP_CHANGE)
                .join(previous).on(previous.ID.eq(OWNERSHIP_CHANGE.PREVIOUS_OWNER_STAFF_ACCOUNT_ID))
                .join(next).on(next.ID.eq(OWNERSHIP_CHANGE.NEW_OWNER_STAFF_ACCOUNT_ID))
                .where(OWNERSHIP_CHANGE.ORGANIZER_ID.eq(organizerId))
                .orderBy(OWNERSHIP_CHANGE.ID.desc())
                .fetch(row -> new OwnerChange(row.value1(), row.value2(), OwnershipChangeMethod.valueOf(row.value3()), row.value4().toInstant()));
    }

    private List<NameChange> nameChangesOf(long organizerId) {
        return dsl.selectFrom(ORGANIZER_NAME_CHANGE)
                .where(ORGANIZER_NAME_CHANGE.ORGANIZER_ID.eq(organizerId))
                .orderBy(ORGANIZER_NAME_CHANGE.ID.desc())
                .fetch(row -> new NameChange(row.getPreviousName(), row.getNewName(), row.getChangedAt().toInstant()));
    }

    private List<Receivable> receivablesOf(long organizerId) {
        return dsl.select(ORGANIZER_RECEIVABLE.ID, EVENT.TITLE, ORGANIZER_RECEIVABLE.AMOUNT, ORGANIZER_RECEIVABLE.STATUS,
                        ORGANIZER_RECEIVABLE.ARISEN_AT)
                .from(ORGANIZER_RECEIVABLE)
                .join(EVENT).on(EVENT.ID.eq(ORGANIZER_RECEIVABLE.EVENT_ID))
                .where(ORGANIZER_RECEIVABLE.ORGANIZER_ID.eq(organizerId))
                .orderBy(ORGANIZER_RECEIVABLE.ID.desc())
                .fetch(row -> new Receivable(row.value1(), row.value2(), row.value3(), "OPEN".equals(row.value4()), row.value5().toInstant()));
    }

    private List<Operation> operationsOf(long organizerId, int limit) {
        return dsl.select(STAFF_ACCOUNT.NICKNAME, STAFF_OPERATION_RECORD.SUMMARY, STAFF_OPERATION_RECORD.OPERATED_AT)
                .from(STAFF_OPERATION_RECORD)
                .join(STAFF_ACCOUNT).on(STAFF_ACCOUNT.ID.eq(STAFF_OPERATION_RECORD.STAFF_ACCOUNT_ID))
                .where(STAFF_OPERATION_RECORD.ORGANIZER_ID.eq(organizerId))
                .orderBy(STAFF_OPERATION_RECORD.ID.desc())
                .limit(limit)
                .fetch(row -> new Operation(row.value1(), row.value2(), row.value3().toInstant()));
    }

    @Override
    public OrganizerContact read(long organizerId) {
        return dsl.select(ORGANIZER_APPLICATION.ORGANIZER_TYPE, ORGANIZER_APPLICATION.NAME, ORGANIZER_APPLICATION.CONTACT_PHONE_NUMBER)
                .from(ORGANIZER_APPLICATION)
                .where(approved(organizerId))
                .orderBy(ORGANIZER_APPLICATION.ID.desc())
                .limit(1)
                .fetchSingle(row -> new OrganizerContact(OrganizerType.valueOf(row.value1()), row.value2(), row.value3()));
    }

    private static Instant instantOf(OffsetDateTime time) {
        return time == null ? null : time.toInstant();
    }
}
