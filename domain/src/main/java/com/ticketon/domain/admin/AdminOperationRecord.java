package com.ticketon.domain.admin;

import com.ticketon.domain.account.AccountKind;
import com.ticketon.domain.account.AccountRef;
import com.ticketon.domain.account.AdminGrade;
import com.ticketon.domain.account.EmailAddress;
import com.ticketon.domain.booking.CancellationInquiry;
import com.ticketon.domain.event.EventCategory;
import com.ticketon.domain.event.EventCorrectionRequest;
import com.ticketon.domain.event.EventPageTakedown;
import com.ticketon.domain.event.EventReportStatus;
import com.ticketon.domain.organizer.OrganizerChangeRequestKind;
import com.ticketon.domain.organizer.OrganizerInformationRequest;
import com.ticketon.domain.organizer.OrganizerName;
import com.ticketon.domain.organizer.OrganizerNameChange;
import com.ticketon.domain.organizer.RejectionReason;
import com.ticketon.domain.organizer.StaffBlock;
import com.ticketon.domain.organizer.SuspensionStage;
import com.ticketon.domain.pricing.Money;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;

/**
 * 관리자 조작 기록 한 줄 — 누가(관리자) · 언제 · 무엇을(조작 종류) · 무엇에(대상 종류·id) · 요약 · 사유.
 * <p>
 * <b>관리자의 모든 조작에 남긴다</b>(docs/01 "관리자 2등급", docs/13 "5. 플랫폼 관리자"). 되돌릴 수 없는 조작을 추적하려면 필요하다.
 * 조작과 같은 트랜잭션에서 남겨, 조작이 이뤄졌는데 기록이 없는 일이 없게 한다(application의 관리자 조작 기록기).
 * <p>
 * 요약은 사람이 목록에서 읽는 한 줄이다(운영진 쪽 예: "초대권 10장 발권 · 운영자 김○○", docs/01). 조작마다 만드는 방법을 이 클래스의
 * 정적 메서드로 둔다({@link #adminAccountIssued}, {@link #organizerApplicationApproved},
 * {@link #organizerApplicationRejected}, {@link #ownershipChangeConfirmed}, {@link #ownershipClaimApproved},
 * {@link #ownershipClaimRejected}, {@link #organizerNameChangeConfirmed}, {@link #organizerChangeRequestApproved},
 * {@link #organizerChangeRequestRejected}).
 * 사유는 관리자가 적은 사유가 있는 조작(정지 사유, 반려 사유 등)만 남기고, 없으면 비어 있다.
 * <p>
 * 보관 기간은 문서에 정해져 있지 않아 지우지 않는다(docs/11 "데이터 보관"에 없음 — 정해지면 파기 작업을 더한다).
 */
public final class AdminOperationRecord {

    private final AccountRef operator;
    private final Instant operatedAt;
    private final AdminOperationKind kind;
    private final long targetId;
    private final String summary;
    private final String reason;

    private AdminOperationRecord(AccountRef operator, Instant operatedAt, AdminOperationKind kind, long targetId,
            String summary, String reason) {
        this.operator = operator;
        this.operatedAt = operatedAt;
        this.kind = kind;
        this.targetId = targetId;
        this.summary = summary;
        this.reason = reason;
    }

    /**
     * 조작 기록 한 줄을 만든다.
     *
     * @param operator   조작한 관리자 — 관리자(ADMIN) 주체
     * @param kind       조작 종류. 대상 종류는 조작 종류가 정한다.
     * @param targetId   대상 id (1 이상)
     * @param summary    요약 — 앞뒤 공백을 걷고, 비어 있으면 안 된다
     * @param reason     관리자가 적은 사유 — 앞뒤 공백을 걷는다. 사유가 없는 조작이면 null.
     * @param operatedAt 조작 일시
     * @throws IllegalArgumentException 관리자가 아닌 주체, 1보다 작은 대상 id, 빈 요약, 공백뿐인 사유
     */
    public static AdminOperationRecord of(AccountRef operator, AdminOperationKind kind, long targetId, String summary,
            String reason, Instant operatedAt) {
        Objects.requireNonNull(operator, "operator");
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(summary, "summary");
        Objects.requireNonNull(operatedAt, "operatedAt");
        if (operator.kind() != AccountKind.ADMIN) {
            throw new IllegalArgumentException("관리자 조작 기록은 관리자 주체만 남깁니다: " + operator.principalName());
        }
        if (targetId < 1) {
            throw new IllegalArgumentException("대상 id는 1 이상이어야 합니다: " + targetId);
        }
        String strippedSummary = summary.strip();
        if (strippedSummary.isEmpty()) {
            throw new IllegalArgumentException("관리자 조작 기록의 요약이 비어 있습니다");
        }
        return new AdminOperationRecord(operator, operatedAt, kind, targetId, strippedSummary, strippedReason(reason));
    }

    /**
     * 관리자 계정 발급 기록 — 대상은 발급한 계정이고, 요약은 "관리자 계정 발급 — 이메일 (등급)"이다. 사유는 없다.
     *
     * @param issuer          발급한 최고 관리자
     * @param issuedAccountId 발급한 관리자 계정 id
     * @param email           발급한 계정의 이메일
     * @param grade           발급한 계정의 등급
     */
    public static AdminOperationRecord adminAccountIssued(AccountRef issuer, long issuedAccountId, EmailAddress email,
            AdminGrade grade, Instant issuedAt) {
        Objects.requireNonNull(email, "email");
        Objects.requireNonNull(grade, "grade");
        return of(issuer, AdminOperationKind.ISSUE_ADMIN_ACCOUNT, issuedAccountId,
                "관리자 계정 발급 — " + email.value() + " (" + grade.displayName() + ")", null, issuedAt);
    }

    /**
     * 주최자 신청 승인 기록 — 대상은 승인한 신청서이고, 요약은 "주최자 신청 승인 — 신청한 이름 또는 단체명"이다. 사유는 없다.
     *
     * @param reviewer      승인한 관리자
     * @param applicationId 승인한 신청서 id
     * @param organizerName 신청한 이름 또는 단체명 — 승인으로 주최자명이 된다
     */
    public static AdminOperationRecord organizerApplicationApproved(AccountRef reviewer, long applicationId,
            OrganizerName organizerName, Instant approvedAt) {
        Objects.requireNonNull(organizerName, "organizerName");
        return of(reviewer, AdminOperationKind.APPROVE_ORGANIZER_APPLICATION, applicationId,
                "주최자 신청 승인 — " + organizerName.value(), null, approvedAt);
    }

    /**
     * 주최자 신청 반려 기록 — 대상은 반려한 신청서이고, 요약은 "주최자 신청 반려 — 신청한 이름 또는 단체명"이다. 사유는 신청한 사람에게 전달한
     * 반려 사유 그대로다(docs/01 "반려 — 사유를 반드시 남기고 전달합니다").
     *
     * @param reviewer      반려한 관리자
     * @param applicationId 반려한 신청서 id
     * @param organizerName 신청한 이름 또는 단체명
     * @param reason        반려 사유
     */
    public static AdminOperationRecord organizerApplicationRejected(AccountRef reviewer, long applicationId,
            OrganizerName organizerName, RejectionReason reason, Instant rejectedAt) {
        Objects.requireNonNull(organizerName, "organizerName");
        Objects.requireNonNull(reason, "reason");
        return of(reviewer, AdminOperationKind.REJECT_ORGANIZER_APPLICATION, applicationId,
                "주최자 신청 반려 — " + organizerName.value(), reason.text(), rejectedAt);
    }

    /**
     * 소유자 변경 사후 확인 기록 — 대상은 확인한 소유자 변경 이력이고, 요약은 "소유자 변경 확인 — 주최자명"이다. 사유는 없다.
     *
     * @param admin             확인한 관리자
     * @param ownershipChangeId 확인한 소유자 변경 이력 id
     * @param organizerName     소유자가 바뀐 주최자의 이름
     */
    public static AdminOperationRecord ownershipChangeConfirmed(AccountRef admin, long ownershipChangeId,
            OrganizerName organizerName, Instant confirmedAt) {
        Objects.requireNonNull(organizerName, "organizerName");
        return of(admin, AdminOperationKind.CONFIRM_OWNERSHIP_CHANGE, ownershipChangeId,
                "소유자 변경 확인 — " + organizerName.value(), null, confirmedAt);
    }

    /**
     * 소유자 이전 신청 승인 기록 — 대상은 승인한 신청이고, 요약은 "소유자 이전 신청 승인 — 주최자명"이다. 사유는 없다.
     *
     * @param admin            승인한 관리자
     * @param ownershipClaimId 승인한 소유자 이전 신청 id
     * @param organizerName    소유자가 바뀐 주최자의 이름
     */
    public static AdminOperationRecord ownershipClaimApproved(AccountRef admin, long ownershipClaimId,
            OrganizerName organizerName, Instant approvedAt) {
        Objects.requireNonNull(organizerName, "organizerName");
        return of(admin, AdminOperationKind.APPROVE_OWNERSHIP_CLAIM, ownershipClaimId,
                "소유자 이전 신청 승인 — " + organizerName.value(), null, approvedAt);
    }

    /**
     * 소유자 이전 신청 반려 기록 — 대상은 반려한 신청이고, 요약은 "소유자 이전 신청 반려 — 주최자명"이다. 사유는 운영진에게 알린 반려 사유
     * 그대로다.
     *
     * @param admin            반려한 관리자
     * @param ownershipClaimId 반려한 소유자 이전 신청 id
     * @param organizerName    신청이 가리킨 주최자의 이름
     * @param reason           반려 사유
     */
    public static AdminOperationRecord ownershipClaimRejected(AccountRef admin, long ownershipClaimId,
            OrganizerName organizerName, RejectionReason reason, Instant rejectedAt) {
        Objects.requireNonNull(organizerName, "organizerName");
        Objects.requireNonNull(reason, "reason");
        return of(admin, AdminOperationKind.REJECT_OWNERSHIP_CLAIM, ownershipClaimId,
                "소유자 이전 신청 반려 — " + organizerName.value(), reason.text(), rejectedAt);
    }

    /**
     * 주최자명 변경 사후 확인 기록 — 대상은 확인한 주최자명 변경 이력이고, 요약은 "주최자명 변경 확인 — 바꾸기 전 이름 → 바꾼 이름"이다. 사유는
     * 없다. 주최자가 그 뒤 이름을 또 바꿔도 확인한 그 한 건을 읽을 수 있게 그때의 두 이름을 적는다.
     *
     * @param admin                 확인한 관리자
     * @param organizerNameChangeId 확인한 주최자명 변경 이력 id
     * @param change                확인한 주최자명 변경 한 건
     */
    public static AdminOperationRecord organizerNameChangeConfirmed(AccountRef admin, long organizerNameChangeId,
            OrganizerNameChange change, Instant confirmedAt) {
        Objects.requireNonNull(change, "change");
        return of(admin, AdminOperationKind.CONFIRM_ORGANIZER_NAME_CHANGE, organizerNameChangeId,
                "주최자명 변경 확인 — " + change.previousName().value() + " → " + change.newName().value(), null,
                confirmedAt);
    }

    /**
     * 정산 계좌 · 사업자 정보 변경 승인 기록 — 대상은 승인한 변경 요청이고, 요약은 "정산 계좌 변경 승인 — 주최자명"(사업자 정보면 "사업자 정보
     * 변경 승인 — 주최자명")이다. 사유는 없다. 계좌번호 · 사업자등록번호 같은 값은 요약에 싣지 않는다 — 새 값은 변경 요청에 남는다.
     *
     * @param admin           승인한 관리자
     * @param changeRequestId 승인한 변경 요청 id
     * @param kind            바꾼 것의 종류
     * @param organizerName   값이 바뀐 주최자의 이름
     */
    public static AdminOperationRecord organizerChangeRequestApproved(AccountRef admin, long changeRequestId,
            OrganizerChangeRequestKind kind, OrganizerName organizerName, Instant approvedAt) {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(organizerName, "organizerName");
        return of(admin, AdminOperationKind.APPROVE_ORGANIZER_CHANGE_REQUEST, changeRequestId,
                kind.label() + " 변경 승인 — " + organizerName.value(), null, approvedAt);
    }

    /**
     * 정산 계좌 · 사업자 정보 변경 반려 기록 — 대상은 반려한 변경 요청이고, 요약은 "정산 계좌 변경 반려 — 주최자명"(사업자 정보면 "사업자 정보
     * 변경 반려 — 주최자명")이다. 사유는 소유자에게 알린 반려 사유 그대로다. 값은 요약에 싣지 않는다.
     *
     * @param admin           반려한 관리자
     * @param changeRequestId 반려한 변경 요청 id
     * @param kind            바꾸려던 것의 종류
     * @param organizerName   요청한 주최자의 이름
     * @param reason          반려 사유
     */
    public static AdminOperationRecord organizerChangeRequestRejected(AccountRef admin, long changeRequestId,
            OrganizerChangeRequestKind kind, OrganizerName organizerName, RejectionReason reason, Instant rejectedAt) {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(organizerName, "organizerName");
        Objects.requireNonNull(reason, "reason");
        return of(admin, AdminOperationKind.REJECT_ORGANIZER_CHANGE_REQUEST, changeRequestId,
                kind.label() + " 변경 반려 — " + organizerName.value(), reason.text(), rejectedAt);
    }

    /**
     * QR 재발행 기록 — 요약은 "QR 재발행 — 행사 이름 · 예매 ...0091 · 2장"이다. 열쇠는 싣지 않는다.
     *
     * @param requestId   처리한 신청 id
     * @param target      행사 이름과 예매번호 — 신청을 알아볼 말
     * @param ticketCount 바꾼 장수
     */
    public static AdminOperationRecord ticketQrReissued(AccountRef admin, long requestId, String target, int ticketCount, Instant reissuedAt) {
        return of(admin, AdminOperationKind.REISSUE_TICKET_QR, requestId, "QR 재발행 — " + target + " · " + ticketCount + "장", null, reissuedAt);
    }

    /** QR 재발행 반려 기록 — 사유는 관객에게 알린 반려 사유 그대로다. 나머지는 {@link #ticketQrReissued}와 같다. */
    public static AdminOperationRecord qrReissueRejected(AccountRef admin, long requestId, String target, RejectionReason reason,
            Instant rejectedAt) {
        return of(admin, AdminOperationKind.REJECT_QR_REISSUE, requestId, "QR 재발행 반려 — " + target, reason.text(), rejectedAt);
    }

    /**
     * 불가항력 확인 기록 — 요약은 "배상 면제 — 여름밤 페스티벌 · 8/29(토) 회차 취소 · 2,800,000원"이다.
     *
     * @param cancellationId 확인한 주최자 취소 이력 id
     * @param target         행사 이름과 취소한 것 — 처리를 알아볼 말
     * @param paid           배상했으면 true, 면제했으면 false
     * @param amount         보류했던 배상 합계
     */
    public static AdminOperationRecord heldCompensationDecided(AccountRef admin, long cancellationId, String target, boolean paid, Money amount,
            Instant decidedAt) {
        return of(admin, paid ? AdminOperationKind.PAY_COMPENSATION : AdminOperationKind.EXEMPT_COMPENSATION, cancellationId,
                "배상 %s — %s · %,d원".formatted(paid ? "지급" : "면제", target, amount.won()), null, decidedAt);
    }

    /**
     * 연기 · 장소 변경 승인 기록.
     *
     * @param target 행사 이름과 바꾼 것 — "새벽의 끝 · 연기 5월 8일(토) 19:00 → 5월 15일(토) 19:00"
     */
    public static AdminOperationRecord eventChangeApproved(AccountRef admin, long requestId, String target, Instant approvedAt) {
        return of(admin, AdminOperationKind.APPROVE_EVENT_CHANGE, requestId, "변경 승인 — " + target, null, approvedAt);
    }

    /** 연기 · 장소 변경 반려 기록 — 사유는 주최자에게 전한 것이다. */
    public static AdminOperationRecord eventChangeRejected(AccountRef admin, long requestId, String target, RejectionReason reason,
            Instant rejectedAt) {
        return of(admin, AdminOperationKind.REJECT_EVENT_CHANGE, requestId, "변경 반려 — " + target, reason.text(), rejectedAt);
    }

    /** 다시 열기 승인 기록. */
    public static AdminOperationRecord organizerReopeningApproved(AccountRef admin, long applicationId, OrganizerName organizerName,
            Instant approvedAt) {
        return of(admin, AdminOperationKind.APPROVE_ORGANIZER_REOPENING, applicationId, "다시 열기 승인 — " + organizerName.value(), null,
                approvedAt);
    }

    /** 다시 열기 반려 기록. */
    public static AdminOperationRecord organizerReopeningRejected(AccountRef admin, long applicationId, OrganizerName organizerName,
            RejectionReason reason, Instant rejectedAt) {
        return of(admin, AdminOperationKind.REJECT_ORGANIZER_REOPENING, applicationId, "다시 열기 반려 — " + organizerName.value(),
                reason.text(), rejectedAt);
    }

    /** 새 주최자 신청을 다시 열기로 돌린 기록. */
    public static AdminOperationRecord applicationTurnedIntoReopening(AccountRef admin, long applicationId, OrganizerName appliedName,
            OrganizerName closedOrganizerName, Instant turnedAt) {
        return of(admin, AdminOperationKind.TURN_APPLICATION_INTO_REOPENING, applicationId,
                "새 신청을 다시 열기로 돌림 — " + appliedName.value() + " → " + closedOrganizerName.value(), null, turnedAt);
    }

    /**
     * 신고 닫기 기록.
     *
     * @param target 행사 이름과 신고 수 — "새벽의 끝 · 2건"
     */
    public static AdminOperationRecord eventReportsClosed(AccountRef admin, long eventId, String target, EventReportStatus result, Instant closedAt) {
        return of(admin, AdminOperationKind.CLOSE_EVENT_REPORTS, eventId, "신고 처리 — " + target + " · " + result.label(), null, closedAt);
    }

    /** 수정 요청 기록 — 사유는 주최자에게 보낸 요청 내용이다. */
    public static AdminOperationRecord eventCorrectionRequested(AccountRef admin, String eventTitle, EventCorrectionRequest request) {
        return of(admin, AdminOperationKind.REQUEST_EVENT_CORRECTION, request.id().orElseThrow(),
                "수정 요청 — %s · %s (기한 %s)".formatted(eventTitle, request.target().label(), request.dueDate()), request.content(),
                request.requestedAt());
    }

    /** 수정 완료 확인 기록. */
    public static AdminOperationRecord eventCorrectionConfirmed(AccountRef admin, String eventTitle, EventCorrectionRequest request,
            Instant confirmedAt) {
        return of(admin, AdminOperationKind.CONFIRM_EVENT_CORRECTION, request.id().orElseThrow(),
                "수정 완료 확인 — %s · %s".formatted(eventTitle, request.target().label()), null, confirmedAt);
    }

    /** 행사 페이지 내리기 기록 — 사유는 주최자에게 전한 것이다. */
    public static AdminOperationRecord eventPageTakenDown(AccountRef admin, String eventTitle, EventPageTakedown takedown) {
        return of(admin, AdminOperationKind.TAKE_DOWN_EVENT_PAGE, takedown.eventId(), "행사 페이지 내리기 — " + eventTitle, takedown.reason(),
                takedown.takenDownAt());
    }

    /** 행사 페이지 다시 올리기 기록. */
    public static AdminOperationRecord eventPageRestored(AccountRef admin, long eventId, String eventTitle, Instant restoredAt) {
        return of(admin, AdminOperationKind.RESTORE_EVENT_PAGE, eventId, "행사 페이지 다시 올리기 — " + eventTitle, null, restoredAt);
    }

    /**
     * 정산 완료 기록.
     *
     * @param target  어느 주최자의 어느 행사인지
     * @param balance 정산액. 마이너스면 미수금으로 남긴 돈이다
     */
    public static AdminOperationRecord settlementCompleted(AccountRef admin, long eventId, String target, long balance, Instant completedAt) {
        return of(admin, AdminOperationKind.COMPLETE_SETTLEMENT, eventId, "정산 완료 — %s · %,d원".formatted(target, balance), null, completedAt);
    }

    /** 미수금 납부 확인 기록. */
    public static AdminOperationRecord receivablePaymentConfirmed(AccountRef admin, long receivableId, String target, Money amount,
            LocalDate paidOn, Instant confirmedAt) {
        return of(admin, AdminOperationKind.CONFIRM_RECEIVABLE_PAYMENT, receivableId,
                "미수금 납부 확인 — %s · %,d원 · 입금일 %s".formatted(target, amount.won(), paidOn), null, confirmedAt);
    }

    /**
     * 공연 지연 대신 처리 기록.
     *
     * @param target 행사 이름과 회차 날짜 — "새벽의 끝 · 5월 8일(토)"
     */
    public static AdminOperationRecord performanceDelayHandled(AccountRef admin, long eventId, String target, int tickets, Instant handledAt) {
        return of(admin, AdminOperationKind.HANDLE_PERFORMANCE_DELAY, eventId, "공연 지연 대신 처리 — %s · %d장 환급".formatted(target, tickets), null,
                handledAt);
    }

    /** 출연자 변경 대신 알림 기록. target은 {@link #performanceDelayHandled}와 같다. */
    public static AdminOperationRecord performerChangeAnnounced(AccountRef admin, long eventId, String target, String description,
            Instant announcedAt) {
        return of(admin, AdminOperationKind.ANNOUNCE_PERFORMER_CHANGE, eventId, "출연자 변경 대신 알림 — %s (%s)".formatted(target, description.strip()),
                null, announcedAt);
    }

    /** 주최자 정지 기록 — 사유는 주최자에게 전한 것이다. */
    public static AdminOperationRecord organizerSuspended(AccountRef admin, long organizerId, OrganizerName organizerName, SuspensionStage stage,
            int events, String reason, Instant suspendedAt) {
        return of(admin, AdminOperationKind.SUSPEND_ORGANIZER, organizerId, "정지 %d단계 — %s%s".formatted(stage.number(), organizerName.value(),
                events == 0 ? "" : " · 행사 " + events + "개"), reason, suspendedAt);
    }

    /** 주최자 정지 해제 기록. */
    public static AdminOperationRecord organizerSuspensionLifted(AccountRef admin, long organizerId, OrganizerName organizerName, Instant liftedAt) {
        return of(admin, AdminOperationKind.LIFT_ORGANIZER_SUSPENSION, organizerId, "정지 해제 — " + organizerName.value(), null, liftedAt);
    }

    /** 사람 차단 풀기 기록. */
    public static AdminOperationRecord staffBlockLifted(AccountRef admin, StaffBlock block, Instant liftedAt) {
        return of(admin, AdminOperationKind.LIFT_STAFF_BLOCK, block.staffAccountId(), "차단 해제 — " + block.name(), null, liftedAt);
    }

    /** 관객 이용 정지 기록 — 이름과 연락처는 남기지 않는다. 대상 id로 찾는다. */
    public static AdminOperationRecord audienceSuspended(AccountRef admin, long audienceAccountId, String reason, Instant suspendedAt) {
        return of(admin, AdminOperationKind.SUSPEND_AUDIENCE, audienceAccountId, "관객 이용 정지", reason, suspendedAt);
    }

    /** 관객 이용 정지 해제 기록. */
    public static AdminOperationRecord audienceSuspensionLifted(AccountRef admin, long audienceAccountId, Instant liftedAt) {
        return of(admin, AdminOperationKind.LIFT_AUDIENCE_SUSPENSION, audienceAccountId, "관객 이용 정지 해제", null, liftedAt);
    }

    /** 대신 취소 문의 등록 기록. bookingNumber는 화면에 보이는 꼴이다. */
    public static AdminOperationRecord cancellationInquiryRegistered(AccountRef admin, CancellationInquiry inquiry, String bookingNumber) {
        return of(admin, AdminOperationKind.REGISTER_CANCELLATION_INQUIRY, inquiry.bookingId(), "대신 취소 문의 등록 — 예매 " + bookingNumber,
                inquiry.errorDescription(), inquiry.registeredAt());
    }

    /** 대신 취소 기록 — 사유는 확인한 오류다. */
    public static AdminOperationRecord bookingCancelledOnBehalf(AccountRef admin, CancellationInquiry inquiry, String bookingNumber, int tickets,
            Money refund, Instant cancelledAt) {
        return of(admin, AdminOperationKind.CANCEL_BOOKING_ON_BEHALF, inquiry.bookingId(),
                "예매 대신 취소 — 예매 %s · %d장 · %,d원 환불".formatted(bookingNumber, tickets, refund.won()), inquiry.errorDescription(), cancelledAt);
    }

    /** 대신 취소 문의 반려 기록. */
    public static AdminOperationRecord cancellationInquiryRejected(AccountRef admin, CancellationInquiry inquiry, String bookingNumber,
            Instant rejectedAt) {
        return of(admin, AdminOperationKind.REJECT_CANCELLATION_INQUIRY, inquiry.bookingId(), "대신 취소 문의 반려 — 예매 " + bookingNumber,
                inquiry.rejectionReason().orElseThrow(), rejectedAt);
    }

    /** 주최자 로고 초기화 기록. */
    public static AdminOperationRecord organizerLogoReset(AccountRef admin, long organizerId, OrganizerName organizerName, Instant resetAt) {
        return of(admin, AdminOperationKind.RESET_ORGANIZER_LOGO, organizerId, "주최자 로고 초기화 — " + organizerName.value(), null, resetAt);
    }

    /** 운영진 닉네임 초기화 기록 — 바꾸기 전 닉네임을 남긴다. */
    public static AdminOperationRecord staffNicknameReset(AccountRef admin, long staffAccountId, String previous, String current, Instant resetAt) {
        return of(admin, AdminOperationKind.RESET_STAFF_NICKNAME, staffAccountId, "닉네임 초기화 — %s → %s".formatted(previous, current), null, resetAt);
    }

    /** 운영진 소개 초기화 기록. */
    public static AdminOperationRecord staffIntroductionReset(AccountRef admin, long staffAccountId, String nickname, Instant resetAt) {
        return of(admin, AdminOperationKind.RESET_STAFF_INTRODUCTION, staffAccountId, "소개 초기화 — " + nickname, null, resetAt);
    }

    /** 카테고리 승격 기록. */
    public static AdminOperationRecord categoryPromoted(AccountRef admin, long categoryId, EventCategory category, Instant promotedAt) {
        return of(admin, AdminOperationKind.PROMOTE_EVENT_CATEGORY, categoryId, "카테고리 승격 — " + category.name().value(), null, promotedAt);
    }

    /** 주최자 정보 제공 요청 등록 기록. */
    public static AdminOperationRecord informationRequestRegistered(AccountRef admin, OrganizerInformationRequest request) {
        return of(admin, AdminOperationKind.REGISTER_ORGANIZER_INFORMATION_REQUEST, request.organizerId(),
                "주최자 정보 제공 요청 등록 — " + request.source(), null, request.registeredAt());
    }

    /** 주최자 정보 제공 기록 — 누구에게 무슨 근거로 주었는지 남긴다. 연락처는 적지 않는다. */
    public static AdminOperationRecord organizerInformationProvided(AccountRef admin, OrganizerInformationRequest request, String bookingNumber) {
        return of(admin, AdminOperationKind.PROVIDE_ORGANIZER_INFORMATION, request.organizerId(), "주최자 정보 제공 — 예매 %s의 관객 · %s (%s)".formatted(
                bookingNumber, request.ground().orElseThrow().label(), request.source()), null, request.closedAt().orElseThrow());
    }

    /** 마케팅 발송 기록. */
    public static AdminOperationRecord marketingMailSent(AccountRef admin, long marketingMailId, String title, int recipients, Instant now) {
        return of(admin, AdminOperationKind.SEND_MARKETING_MAIL, marketingMailId, "마케팅 발송 — '%s' · %,d명".formatted(title, recipients), null, now);
    }

    /** 주최자 정보 제공 거절 기록. */
    public static AdminOperationRecord informationRequestRejected(AccountRef admin, OrganizerInformationRequest request) {
        return of(admin, AdminOperationKind.REJECT_ORGANIZER_INFORMATION_REQUEST, request.organizerId(), "주최자 정보 제공 거절 — " + request.source(),
                request.rejectionReason().orElseThrow(), request.closedAt().orElseThrow());
    }

    /** 조작한 관리자. */
    public AccountRef operator() {
        return operator;
    }

    /** 조작한 관리자의 계정 id. */
    public long adminAccountId() {
        return operator.id();
    }

    public Instant operatedAt() {
        return operatedAt;
    }

    public AdminOperationKind kind() {
        return kind;
    }

    /** 대상 종류 — 조작 종류가 정한다. */
    public AdminOperationTargetKind targetKind() {
        return kind.targetKind();
    }

    public long targetId() {
        return targetId;
    }

    public String summary() {
        return summary;
    }

    /** 관리자가 적은 사유. 사유가 없는 조작이면 비어 있다. */
    public Optional<String> reason() {
        return Optional.ofNullable(reason);
    }

    private static String strippedReason(String reason) {
        if (reason == null) {
            return null;
        }
        String stripped = reason.strip();
        if (stripped.isEmpty()) {
            throw new IllegalArgumentException("사유가 공백뿐입니다. 사유가 없는 조작이면 null로 넘깁니다");
        }
        return stripped;
    }
}
