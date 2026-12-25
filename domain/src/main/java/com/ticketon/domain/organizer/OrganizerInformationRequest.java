package com.ticketon.domain.organizer;

import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.policy.QuantityPolicy;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;

/**
 * 비사업자 주최자 정보 제공 요청 — 분쟁이 생긴 예매의 관객에게 주최자의 이름과 연락처를 달라는 것(docs/01 "판매자 정보"). 관리자가 공문이나 메일을
 * 보고 등록하고, 근거를 확인한 뒤 제공하거나 거절한다. 누구에게 무슨 근거로 주었는지가 이 기록에 남는다.
 */
public final class OrganizerInformationRequest {

    private final Long id;
    private final long organizerId;
    private final long bookingId;
    private final String requester;
    private final String caseNumber;
    private final Instant registeredAt;
    private InformationRequestStatus status;
    private Instant closedAt;
    private InformationProvisionGround ground;
    private String rejectionReason;

    private OrganizerInformationRequest(Long id, long organizerId, long bookingId, String requester, String caseNumber, Instant registeredAt,
            InformationRequestStatus status, Instant closedAt, InformationProvisionGround ground, String rejectionReason) {
        this.id = id;
        this.organizerId = organizerId;
        this.bookingId = bookingId;
        this.requester = withinLength(requester, QuantityPolicy.INFORMATION_REQUESTER_MAXIMUM_LENGTH);
        this.caseNumber = caseNumber == null || caseNumber.isBlank() ? null
                : withinLength(caseNumber, QuantityPolicy.INFORMATION_REQUESTER_MAXIMUM_LENGTH);
        this.registeredAt = Objects.requireNonNull(registeredAt, "registeredAt");
        this.status = Objects.requireNonNull(status, "status");
        this.closedAt = closedAt;
        this.ground = ground;
        this.rejectionReason = rejectionReason;
        if ((status == InformationRequestStatus.WAITING) != (closedAt == null) || (status == InformationRequestStatus.PROVIDED) != (ground != null)
                || (status == InformationRequestStatus.REJECTED) != (rejectionReason != null)) {
            throw new IllegalArgumentException("상태와 처리 결과가 맞지 않습니다: " + status);
        }
    }

    /**
     * 등록한다.
     *
     * @param businessStatus 그 주최자가 사업자인지
     * @param requester      요청한 곳 — 분쟁조정기구, 법원, 또는 동의한 주최자
     * @param caseNumber     사건번호. 없으면 null
     * @throws RuleViolationException 사업자면({@link OrganizerErrorCode#ORGANIZER_INFORMATION_ALREADY_PUBLIC})
     */
    public static OrganizerInformationRequest register(long organizerId, BusinessStatus businessStatus, long bookingId, String requester,
            String caseNumber, Instant now) {
        if (businessStatus == BusinessStatus.BUSINESS) {
            throw new RuleViolationException(OrganizerErrorCode.ORGANIZER_INFORMATION_ALREADY_PUBLIC, "주최자 " + organizerId);
        }
        return new OrganizerInformationRequest(null, organizerId, bookingId, requester, caseNumber, now, InformationRequestStatus.WAITING, null,
                null, null);
    }

    /** 저장소에서 읽은 값으로 되살린다. */
    public static OrganizerInformationRequest restore(long id, long organizerId, long bookingId, String requester, String caseNumber,
            Instant registeredAt, InformationRequestStatus status, Instant closedAt, InformationProvisionGround ground, String rejectionReason) {
        return new OrganizerInformationRequest(id, organizerId, bookingId, requester, caseNumber, registeredAt, status, closedAt, ground,
                rejectionReason);
    }

    /** 근거를 확인하고 관객에게 준다. */
    public void provide(InformationProvisionGround provisionGround, Instant now) {
        close(InformationRequestStatus.PROVIDED, now);
        ground = Objects.requireNonNull(provisionGround, "provisionGround");
    }

    /** 근거가 없어 주지 않는다. */
    public void reject(String reason, Instant now) {
        close(InformationRequestStatus.REJECTED, now);
        rejectionReason = withinLength(reason, QuantityPolicy.ADMIN_ACTION_REASON_MAXIMUM_LENGTH);
    }

    private void close(InformationRequestStatus result, Instant now) {
        if (status != InformationRequestStatus.WAITING) {
            throw new RuleViolationException(OrganizerErrorCode.INFORMATION_REQUEST_ALREADY_CLOSED, "요청 " + id + ", 상태 " + status);
        }
        status = result;
        closedAt = Objects.requireNonNull(now, "now");
    }

    private static String withinLength(String text, int maximum) {
        String stripped = text.strip();
        if (stripped.isEmpty() || stripped.length() > maximum) {
            throw new IllegalArgumentException("요청에 적는 글의 길이가 맞지 않습니다: " + stripped.length());
        }
        return stripped;
    }

    /** 저장 전이면 비어 있다. */
    public OptionalLong id() {
        return id == null ? OptionalLong.empty() : OptionalLong.of(id);
    }

    public long organizerId() {
        return organizerId;
    }

    /** 정보를 받을 관객의 예매 건. */
    public long bookingId() {
        return bookingId;
    }

    public String requester() {
        return requester;
    }

    public Optional<String> caseNumber() {
        return Optional.ofNullable(caseNumber);
    }

    /** 기록에 적는 "요청한 곳 · 사건번호". */
    public String source() {
        return caseNumber == null ? requester : requester + " · " + caseNumber;
    }

    public Instant registeredAt() {
        return registeredAt;
    }

    public InformationRequestStatus status() {
        return status;
    }

    public Optional<Instant> closedAt() {
        return Optional.ofNullable(closedAt);
    }

    /** 제공했을 때만 있다. */
    public Optional<InformationProvisionGround> ground() {
        return Optional.ofNullable(ground);
    }

    /** 거절했을 때만 있다. */
    public Optional<String> rejectionReason() {
        return Optional.ofNullable(rejectionReason);
    }
}
