package com.ticketon.persistence.admin;

import static com.ticketon.persistence.jooq.Tables.BOOKING;
import static com.ticketon.persistence.jooq.Tables.CANCELLATION_INQUIRY;
import static com.ticketon.persistence.jooq.Tables.EVENT;
import static com.ticketon.persistence.jooq.Tables.EVENT_CHANGE_REQUEST;
import static com.ticketon.persistence.jooq.Tables.EVENT_CHANGE_REQUEST_SESSION;
import static com.ticketon.persistence.jooq.Tables.EVENT_CORRECTION_REQUEST;
import static com.ticketon.persistence.jooq.Tables.EVENT_DATE;
import static com.ticketon.persistence.jooq.Tables.EVENT_PAGE_TAKEDOWN;
import static com.ticketon.persistence.jooq.Tables.EVENT_REPORT;
import static com.ticketon.persistence.jooq.Tables.EVENT_SESSION;
import static com.ticketon.persistence.jooq.Tables.ORGANIZER;
import static com.ticketon.persistence.jooq.Tables.ORGANIZER_APPLICATION;
import static com.ticketon.persistence.jooq.Tables.ORGANIZER_CANCELLATION;
import static com.ticketon.persistence.jooq.Tables.ORGANIZER_CHANGE_REQUEST;
import static com.ticketon.persistence.jooq.Tables.ORGANIZER_INFORMATION_REQUEST;
import static com.ticketon.persistence.jooq.Tables.ORGANIZER_NAME_CHANGE;
import static com.ticketon.persistence.jooq.Tables.ORGANIZER_RECEIVABLE;
import static com.ticketon.persistence.jooq.Tables.OWNERSHIP_CHANGE;
import static com.ticketon.persistence.jooq.Tables.OWNERSHIP_CLAIM;
import static com.ticketon.persistence.jooq.Tables.QR_REISSUE_REQUEST;
import static com.ticketon.persistence.jooq.Tables.QR_REISSUE_REQUEST_TICKET;
import static com.ticketon.persistence.jooq.Tables.STAFF_ACCOUNT;
import static com.ticketon.persistence.jooq.Tables.TICKET;
import static com.ticketon.persistence.jooq.Tables.TICKET_SESSION;
import static org.jooq.impl.DSL.count;
import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.max;
import static org.jooq.impl.DSL.min;
import static org.jooq.impl.DSL.multiset;
import static org.jooq.impl.DSL.notExists;
import static org.jooq.impl.DSL.select;
import static org.jooq.impl.DSL.selectDistinct;
import static org.jooq.impl.DSL.selectOne;

import com.ticketon.application.admin.port.out.AdminWorkQueueQueryPort;
import com.ticketon.application.admin.query.AdminWorkKind;
import com.ticketon.application.admin.query.PendingAdminWork;
import com.ticketon.common.KoreanTime;
import com.ticketon.domain.booking.BookingNumber;
import com.ticketon.domain.booking.CancellationInquiryStatus;
import com.ticketon.domain.event.EventChangeHistoryTarget;
import com.ticketon.domain.event.EventCorrectionStatus;
import com.ticketon.domain.event.EventReportStatus;
import com.ticketon.domain.eventchange.CompensationDecision;
import com.ticketon.domain.eventchange.EventChangeRequestKind;
import com.ticketon.domain.eventchange.EventChangeRequestStatus;
import com.ticketon.domain.organizer.OrganizerApplicationKind;
import com.ticketon.domain.organizer.InformationRequestStatus;
import com.ticketon.domain.organizer.OrganizerApplicationStatus;
import com.ticketon.domain.organizer.OrganizerChangeRequestKind;
import com.ticketon.domain.organizer.OrganizerChangeRequestStatus;
import com.ticketon.domain.organizer.OwnershipChangeMethod;
import com.ticketon.domain.organizer.OwnershipClaimStatus;
import com.ticketon.domain.settlement.ReceivableStatus;
import com.ticketon.domain.ticket.QrReissueStatus;
import com.ticketon.domain.ticket.TicketCancellationReason;
import com.ticketon.persistence.jooq.tables.StaffAccount;
import com.ticketon.persistence.jooq.tables.records.EventCorrectionRequestRecord;
import com.ticketon.domain.ticket.TicketParentKind;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.Record1;
import org.springframework.stereotype.Component;

/**
 * 관리자 처리 목록 조회 어댑터 — 요청 종류마다 원천 표에서 아직 처리하지 않은 줄을 읽어 한 목록으로 모은다. 도메인 객체를 만들지 않는다.
 * <ul>
 *   <li>주최자 신청 — 신청서 표(organizer_application — V8)의 심사 중인 줄. 제목은 신청한 이름 또는 단체명, 접수 일시는 제출 일시다.
 *       담당자 연락처 · 사업자 정보 · 정산 계좌는 읽지 않는다.</li>
 *   <li>소유자 변경 — 소유자 변경 이력 표(ownership_change — V13)의 확인 전인 소유자 넘기기 줄. 소유자 이전 신청을 승인해 바꾼 줄(V14
 *       method = CLAIM_APPROVAL)은 관리자가 확인한 뒤 바꾼 것이라 담지 않는다. 제목은 "주최자명 · 넘긴 사람 → 받은 사람"이고 사람은
 *       공개 프로필의 닉네임으로 적는다(탈퇴해도 닉네임은 남는다). 접수 일시는 넘긴 일시다.</li>
 *   <li>소유자 이전 신청 — 소유자 이전 신청 표(ownership_claim — V14)의 심사 중인 줄. 제목은 "주최자명 · 신청한 사람"이고 사람은 공개
 *       프로필의 닉네임으로 적는다. 접수 일시는 신청 일시다. 사유는 심사 화면에서 본다.</li>
 *   <li>주최자명 변경 — 주최자명 변경 이력 표(organizer_name_change — V17)의 확인 전인 줄. 제목은 "바꾸기 전 이름 → 바꾼 이름"으로 그 한
 *       건의 두 이름을 그대로 적는다 — 그 뒤 또 바꿨어도 줄마다 무엇을 무엇으로 바꿨는지 읽힌다. 접수 일시는 바꾼 일시다.</li>
 *   <li>정산 계좌 · 사업자 정보 변경 확인 — 변경 요청 표(organizer_change_request — V18)의 확인 중인 줄. 제목은 "주최자명 · 정산 계좌 변경"
 *       (또는 "주최자명 · 사업자 정보 변경")이고 새 값(계좌번호 · 사업자등록번호 등)은 읽지 않는다. 접수 일시는 요청 일시다.</li>
 *   <li>QR 재발행 — QR 재발행 신청 표(qr_reissue_request — V46)의 기다리는 줄. 제목은 "행사 이름 · 예매 ...0091"이고 취소되지 않은 티켓의
 *       관람일을 함께 읽는다. 접수 일시는 신청 일시다.</li>
 *   <li>예매 대신 취소 문의 — 문의 표(cancellation_inquiry — V60)의 기다리는 줄. 제목은 "행사 이름 · 예매 ...0134"이고 취소되지 않은 티켓의 관람일을
 *       함께 읽는다. 접수 일시는 문의 메일이 도착한 일시다.</li>
 *   <li>불가항력 확인 — 주최자 취소 이력 표(organizer_cancellation — V48)의 배상을 정하지 않은 줄. 제목은 "행사 이름 · 회차 취소"이고 접수 일시는 취소한
 *       일시다. 정산 기한을 세도록 행사가 끝나는 날(취소하지 않은 마지막 날, 모두 취소됐으면 취소한 날)을 함께 읽는다.</li>
 *   <li>연기 · 장소 변경 승인 — 변경 신청 표(event_change_request — V50)의 기다리는 줄. 제목은 "행사 이름 · 연기"이고 접수 일시는 신청 일시다. 연기는 그
 *       회차, 장소 변경은 취소하지 않은 회차의 지금 날짜를 함께 읽는다.</li>
 *   <li>신고 — 신고 표(event_report — V54)의 기다리는 줄을 행사마다 묶는다. 제목은 "행사 이름 · 신고 2건"이고 접수 일시는 먼저 받은 것이다. 취소하지 않은
 *       회차의 날짜를 함께 읽는다.</li>
 *   <li>수정 요청 — 수정 요청 표(event_correction_request — V54)의 끝나지 않은 줄. 제목은 "행사 이름 · 소개 수정 완료"다. 아직 고치지 않은 요청은 기한을
 *       함께 읽고 접수 일시는 요청한 일시다. 페이지를 내린 행사면 담지 않는다.</li>
 * </ul>
 * 다른 종류는 그 기능의 이슈가 원천 조회를 하나씩 더해 {@link #pendingWork}에 잇는다.
 */
@Component
public class AdminWorkQueueQueryPersistenceAdapter implements AdminWorkQueueQueryPort {

    private static final Comparator<PendingAdminWork> RECEIVED_ORDER = Comparator
            .comparing(PendingAdminWork::receivedAt)
            .thenComparing(PendingAdminWork::kind)
            .thenComparingLong(PendingAdminWork::targetId);

    private final DSLContext dsl;

    public AdminWorkQueueQueryPersistenceAdapter(DSLContext dsl) {
        this.dsl = dsl;
    }

    @Override
    public List<PendingAdminWork> pendingWork() {
        return Stream.of(pendingOrganizerApplications(), unconfirmedOwnershipChanges(), pendingOwnershipClaims(),
                        unconfirmedOrganizerNameChanges(), pendingOrganizerChangeRequests(), pendingQrReissues(), waitingCancellationInquiries(), waitingInformationRequests(),
                        pendingForceMajeureReviews(), pendingEventChangeRequests(), pendingEventReports(), openEventCorrections(),
                        openReceivables())
                .flatMap(List::stream)
                .sorted(RECEIVED_ORDER)
                .toList();
    }

    private List<PendingAdminWork> pendingOrganizerApplications() {
        return dsl.select(ORGANIZER_APPLICATION.ID, ORGANIZER_APPLICATION.KIND, ORGANIZER_APPLICATION.NAME, ORGANIZER.NAME,
                        ORGANIZER_APPLICATION.SUBMITTED_AT)
                .from(ORGANIZER_APPLICATION)
                .join(ORGANIZER).on(ORGANIZER.ID.eq(ORGANIZER_APPLICATION.ORGANIZER_ID))
                .where(ORGANIZER_APPLICATION.STATUS.eq(OrganizerApplicationStatus.UNDER_REVIEW.name()))
                .fetch(row -> switch (OrganizerApplicationKind.valueOf(row.value2())) {
                    case NEW -> new PendingAdminWork(AdminWorkKind.ORGANIZER_APPLICATION, row.value1(), row.value3(),
                            row.value5().toInstant());
                    case REOPENING -> new PendingAdminWork(AdminWorkKind.ORGANIZER_REOPENING, row.value1(), row.value4(),
                            row.value5().toInstant());
                });
    }

    private List<PendingAdminWork> pendingOwnershipClaims() {
        return dsl.select(OWNERSHIP_CLAIM.ID, ORGANIZER.NAME, STAFF_ACCOUNT.NICKNAME, OWNERSHIP_CLAIM.SUBMITTED_AT)
                .from(OWNERSHIP_CLAIM)
                .join(ORGANIZER).on(ORGANIZER.ID.eq(OWNERSHIP_CLAIM.ORGANIZER_ID))
                .join(STAFF_ACCOUNT).on(STAFF_ACCOUNT.ID.eq(OWNERSHIP_CLAIM.CLAIMANT_STAFF_ACCOUNT_ID))
                .where(OWNERSHIP_CLAIM.STATUS.eq(OwnershipClaimStatus.UNDER_REVIEW.name()))
                .fetch(row -> new PendingAdminWork(AdminWorkKind.OWNERSHIP_CLAIM, row.value1(),
                        row.value2() + " · " + row.value3(), row.value4().toInstant()));
    }

    private List<PendingAdminWork> unconfirmedOrganizerNameChanges() {
        return dsl.select(ORGANIZER_NAME_CHANGE.ID, ORGANIZER_NAME_CHANGE.PREVIOUS_NAME, ORGANIZER_NAME_CHANGE.NEW_NAME,
                        ORGANIZER_NAME_CHANGE.CHANGED_AT)
                .from(ORGANIZER_NAME_CHANGE)
                .where(ORGANIZER_NAME_CHANGE.CONFIRMED_AT.isNull())
                .fetch(row -> new PendingAdminWork(AdminWorkKind.ORGANIZER_NAME_CHANGE, row.value1(),
                        row.value2() + " → " + row.value3(), row.value4().toInstant()));
    }

    private List<PendingAdminWork> pendingOrganizerChangeRequests() {
        return dsl.select(ORGANIZER_CHANGE_REQUEST.ID, ORGANIZER.NAME, ORGANIZER_CHANGE_REQUEST.KIND,
                        ORGANIZER_CHANGE_REQUEST.REQUESTED_AT)
                .from(ORGANIZER_CHANGE_REQUEST)
                .join(ORGANIZER).on(ORGANIZER.ID.eq(ORGANIZER_CHANGE_REQUEST.ORGANIZER_ID))
                .where(ORGANIZER_CHANGE_REQUEST.STATUS.eq(OrganizerChangeRequestStatus.UNDER_REVIEW.name()))
                .fetch(row -> new PendingAdminWork(AdminWorkKind.ORGANIZER_CHANGE_REQUEST, row.value1(),
                        row.value2() + " · " + OrganizerChangeRequestKind.valueOf(row.value3()).label() + " 변경",
                        row.value4().toInstant()));
    }

    private List<PendingAdminWork> pendingQrReissues() {
        return dsl.select(QR_REISSUE_REQUEST.ID, EVENT.TITLE, BOOKING.BOOKING_NUMBER, QR_REISSUE_REQUEST.REQUESTED_AT,
                        multiset(selectDistinct(EVENT_DATE.CALENDAR_DATE)
                                .from(QR_REISSUE_REQUEST_TICKET)
                                .join(TICKET).on(TICKET.ID.eq(QR_REISSUE_REQUEST_TICKET.TICKET_ID))
                                .join(TICKET_SESSION).on(TICKET_SESSION.TICKET_ID.eq(TICKET.ID))
                                .join(EVENT_SESSION).on(EVENT_SESSION.ID.eq(TICKET_SESSION.SESSION_ID))
                                .join(EVENT_DATE).on(EVENT_DATE.ID.eq(EVENT_SESSION.DATE_ID))
                                .where(QR_REISSUE_REQUEST_TICKET.REQUEST_ID.eq(QR_REISSUE_REQUEST.ID))
                                .and(TICKET.CANCELLED_AT.isNull())
                                .and(TICKET_SESSION.FORFEITED_AT.isNull()))
                                .convertFrom(dates -> dates.map(Record1::value1)))
                .from(QR_REISSUE_REQUEST)
                .join(EVENT).on(EVENT.ID.eq(QR_REISSUE_REQUEST.EVENT_ID))
                .join(BOOKING).on(BOOKING.ID.eq(QR_REISSUE_REQUEST.BOOKING_ID))
                .where(QR_REISSUE_REQUEST.STATUS.eq(QrReissueStatus.REQUESTED.name()))
                .fetch(row -> new PendingAdminWork(AdminWorkKind.QR_REISSUE, row.value1(),
                        row.value2() + " · 예매 " + new BookingNumber(row.value3()).shown(), row.value4().toInstant(), row.value5()));
    }

    private List<PendingAdminWork> waitingInformationRequests() {
        return dsl.select(ORGANIZER_INFORMATION_REQUEST.ID, ORGANIZER.NAME, ORGANIZER_INFORMATION_REQUEST.REGISTERED_AT)
                .from(ORGANIZER_INFORMATION_REQUEST)
                .join(ORGANIZER).on(ORGANIZER.ID.eq(ORGANIZER_INFORMATION_REQUEST.ORGANIZER_ID))
                .where(ORGANIZER_INFORMATION_REQUEST.STATUS.eq(InformationRequestStatus.WAITING.name()))
                .fetch(row -> new PendingAdminWork(AdminWorkKind.ORGANIZER_INFORMATION_REQUEST, row.value1(), row.value2(),
                        row.value3().toInstant(), List.of()));
    }

    private List<PendingAdminWork> waitingCancellationInquiries() {
        return dsl.select(CANCELLATION_INQUIRY.ID, EVENT.TITLE, BOOKING.BOOKING_NUMBER, CANCELLATION_INQUIRY.INQUIRED_AT,
                        multiset(selectDistinct(EVENT_DATE.CALENDAR_DATE)
                                .from(TICKET)
                                .join(TICKET_SESSION).on(TICKET_SESSION.TICKET_ID.eq(TICKET.ID))
                                .join(EVENT_SESSION).on(EVENT_SESSION.ID.eq(TICKET_SESSION.SESSION_ID))
                                .join(EVENT_DATE).on(EVENT_DATE.ID.eq(EVENT_SESSION.DATE_ID))
                                .where(TICKET.PARENT_KIND.eq(TicketParentKind.BOOKING.name()))
                                .and(TICKET.PARENT_ID.eq(BOOKING.ID))
                                .and(TICKET.CANCELLED_AT.isNull())
                                .and(TICKET_SESSION.FORFEITED_AT.isNull()))
                                .convertFrom(dates -> dates.map(Record1::value1)))
                .from(CANCELLATION_INQUIRY)
                .join(BOOKING).on(BOOKING.ID.eq(CANCELLATION_INQUIRY.BOOKING_ID))
                .join(EVENT).on(EVENT.ID.eq(BOOKING.EVENT_ID))
                .where(CANCELLATION_INQUIRY.STATUS.eq(CancellationInquiryStatus.WAITING.name()))
                .fetch(row -> new PendingAdminWork(AdminWorkKind.CANCELLATION_INQUIRY, row.value1(),
                        row.value2() + " · 예매 " + new BookingNumber(row.value3()).shown(), row.value4().toInstant(), row.value5()));
    }

    private List<PendingAdminWork> pendingForceMajeureReviews() {
        Field<LocalDate> lastDate = field(select(max(EVENT_DATE.CALENDAR_DATE)).from(EVENT_SESSION)
                .join(EVENT_DATE).on(EVENT_DATE.ID.eq(EVENT_SESSION.DATE_ID))
                .where(EVENT_SESSION.EVENT_ID.eq(ORGANIZER_CANCELLATION.EVENT_ID)).and(EVENT_SESSION.CANCELLED_AT.isNull()));
        return dsl.select(ORGANIZER_CANCELLATION.ID, EVENT.TITLE, ORGANIZER_CANCELLATION.REASON, ORGANIZER_CANCELLATION.OCCURRED_AT, lastDate)
                .from(ORGANIZER_CANCELLATION)
                .join(EVENT).on(EVENT.ID.eq(ORGANIZER_CANCELLATION.EVENT_ID))
                .where(ORGANIZER_CANCELLATION.COMPENSATION_DECISION.eq(CompensationDecision.AWAITING.name()))
                .fetch(row -> new PendingAdminWork(AdminWorkKind.FORCE_MAJEURE_REVIEW, row.value1(),
                        row.value2() + " · " + TicketCancellationReason.valueOf(row.value3()).label(), row.value4().toInstant(),
                        List.of(row.value5() == null ? KoreanTime.toDate(row.value4().toInstant()) : row.value5())));
    }

    private List<PendingAdminWork> pendingEventChangeRequests() {
        return dsl.select(EVENT_CHANGE_REQUEST.ID, EVENT.TITLE, EVENT_CHANGE_REQUEST.KIND, EVENT_CHANGE_REQUEST.REQUESTED_AT,
                        multiset(selectDistinct(EVENT_DATE.CALENDAR_DATE)
                                .from(EVENT_SESSION)
                                .join(EVENT_DATE).on(EVENT_DATE.ID.eq(EVENT_SESSION.DATE_ID))
                                .where(EVENT_SESSION.EVENT_ID.eq(EVENT_CHANGE_REQUEST.EVENT_ID))
                                .and(EVENT_SESSION.CANCELLED_AT.isNull())
                                .and(EVENT_CHANGE_REQUEST.KIND.eq(EventChangeRequestKind.VENUE_CHANGE.name())
                                        .or(EVENT_SESSION.ID.in(select(EVENT_CHANGE_REQUEST_SESSION.SESSION_ID).from(EVENT_CHANGE_REQUEST_SESSION)
                                                .where(EVENT_CHANGE_REQUEST_SESSION.REQUEST_ID.eq(EVENT_CHANGE_REQUEST.ID))))))
                                .convertFrom(dates -> dates.map(Record1::value1)))
                .from(EVENT_CHANGE_REQUEST)
                .join(EVENT).on(EVENT.ID.eq(EVENT_CHANGE_REQUEST.EVENT_ID))
                .where(EVENT_CHANGE_REQUEST.STATUS.eq(EventChangeRequestStatus.REQUESTED.name()))
                .fetch(row -> new PendingAdminWork(AdminWorkKind.EVENT_CHANGE_REQUEST, row.value1(),
                        row.value2() + " · " + EventChangeRequestKind.valueOf(row.value3()).label(), row.value4().toInstant(), row.value5()));
    }

    private List<PendingAdminWork> pendingEventReports() {
        return dsl.select(EVENT.ID, EVENT.TITLE, count(), min(EVENT_REPORT.RECEIVED_AT),
                        multiset(selectDistinct(EVENT_DATE.CALENDAR_DATE)
                                .from(EVENT_SESSION)
                                .join(EVENT_DATE).on(EVENT_DATE.ID.eq(EVENT_SESSION.DATE_ID))
                                .where(EVENT_SESSION.EVENT_ID.eq(EVENT.ID))
                                .and(EVENT_SESSION.CANCELLED_AT.isNull())
                                .and(EVENT_SESSION.DELETED_AT.isNull()))
                                .convertFrom(dates -> dates.map(Record1::value1)))
                .from(EVENT_REPORT)
                .join(EVENT).on(EVENT.ID.eq(EVENT_REPORT.EVENT_ID))
                .where(EVENT_REPORT.STATUS.eq(EventReportStatus.RECEIVED.name()))
                .groupBy(EVENT.ID, EVENT.TITLE)
                .fetch(row -> new PendingAdminWork(AdminWorkKind.EVENT_REPORT, row.value1(),
                        "%s · 신고 %d건".formatted(row.value2(), row.value3()), row.value4().toInstant(), row.value5()));
    }

    private List<PendingAdminWork> openEventCorrections() {
        return dsl.select(EVENT_CORRECTION_REQUEST, EVENT.TITLE)
                .from(EVENT_CORRECTION_REQUEST)
                .join(EVENT).on(EVENT.ID.eq(EVENT_CORRECTION_REQUEST.EVENT_ID))
                .where(EVENT_CORRECTION_REQUEST.STATUS.eq(EventCorrectionStatus.FIXED.name())
                        .or(EVENT_CORRECTION_REQUEST.STATUS.eq(EventCorrectionStatus.REQUESTED.name())
                                .and(notExists(selectOne().from(EVENT_PAGE_TAKEDOWN)
                                        .where(EVENT_PAGE_TAKEDOWN.EVENT_ID.eq(EVENT.ID))
                                        .and(EVENT_PAGE_TAKEDOWN.RESTORED_AT.isNull())))))
                .fetch(row -> {
                    EventCorrectionRequestRecord correction = row.value1();
                    boolean fixed = correction.getFixedAt() != null;
                    return new PendingAdminWork(AdminWorkKind.EVENT_CORRECTION, correction.getId(),
                            "%s · %s %s".formatted(row.value2(), EventChangeHistoryTarget.valueOf(correction.getTarget()).label(),
                                    fixed ? "수정 완료" : "수정 기한 지남"),
                            (fixed ? correction.getFixedAt() : correction.getRequestedAt()).toInstant(),
                            fixed ? List.of() : List.of(correction.getDueDate()));
                });
    }

    private List<PendingAdminWork> openReceivables() {
        return dsl.select(ORGANIZER_RECEIVABLE.ID, ORGANIZER.NAME, EVENT.TITLE, ORGANIZER_RECEIVABLE.ARISEN_AT)
                .from(ORGANIZER_RECEIVABLE)
                .join(ORGANIZER).on(ORGANIZER.ID.eq(ORGANIZER_RECEIVABLE.ORGANIZER_ID))
                .join(EVENT).on(EVENT.ID.eq(ORGANIZER_RECEIVABLE.EVENT_ID))
                .where(ORGANIZER_RECEIVABLE.STATUS.eq(ReceivableStatus.OPEN.name()))
                .fetch(row -> new PendingAdminWork(AdminWorkKind.RECEIVABLE_PAYMENT, row.value1(), row.value2() + " · " + row.value3(),
                        row.value4().toInstant()));
    }

    private List<PendingAdminWork> unconfirmedOwnershipChanges() {
        StaffAccount previousOwner = STAFF_ACCOUNT.as("previous_owner");
        StaffAccount newOwner = STAFF_ACCOUNT.as("new_owner");
        return dsl.select(OWNERSHIP_CHANGE.ID, ORGANIZER.NAME, previousOwner.NICKNAME, newOwner.NICKNAME,
                        OWNERSHIP_CHANGE.CHANGED_AT)
                .from(OWNERSHIP_CHANGE)
                .join(ORGANIZER).on(ORGANIZER.ID.eq(OWNERSHIP_CHANGE.ORGANIZER_ID))
                .join(previousOwner).on(previousOwner.ID.eq(OWNERSHIP_CHANGE.PREVIOUS_OWNER_STAFF_ACCOUNT_ID))
                .join(newOwner).on(newOwner.ID.eq(OWNERSHIP_CHANGE.NEW_OWNER_STAFF_ACCOUNT_ID))
                .where(OWNERSHIP_CHANGE.CONFIRMED_AT.isNull())
                .and(OWNERSHIP_CHANGE.METHOD.eq(OwnershipChangeMethod.OWNER_HANDOVER.name()))
                .fetch(row -> new PendingAdminWork(AdminWorkKind.OWNERSHIP_CHANGE, row.value1(),
                        row.value2() + " · " + row.value3() + " → " + row.value4(), row.value5().toInstant()));
    }
}
