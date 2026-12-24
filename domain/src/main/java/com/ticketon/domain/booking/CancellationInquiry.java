package com.ticketon.domain.booking;

import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.policy.ProposedPolicy;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;

/**
 * 예매 대신 취소 문의 — 관객이 기한 안에 취소하려 했는데 우리 쪽 오류로 못 했다고 메일로 알린 것(docs/08 "관리자 대신 취소"). 관리자가 메일을 보고
 * 등록한다. <b>환불 금액은 문의한 시각으로 셈한다</b> — 관리자가 언제 처리하든 같고, 관리자가 정하지 않는다.
 */
public final class CancellationInquiry {

    private final Long id;
    private final long bookingId;
    private final Instant inquiredAt;
    private final String errorDescription;
    private final Instant registeredAt;
    private CancellationInquiryStatus status;
    private Instant closedAt;
    private String rejectionReason;

    private CancellationInquiry(Long id, long bookingId, Instant inquiredAt, String errorDescription, Instant registeredAt,
            CancellationInquiryStatus status, Instant closedAt, String rejectionReason) {
        this.id = id;
        this.bookingId = bookingId;
        this.inquiredAt = Objects.requireNonNull(inquiredAt, "inquiredAt");
        this.errorDescription = withinLength(errorDescription);
        this.registeredAt = Objects.requireNonNull(registeredAt, "registeredAt");
        this.status = Objects.requireNonNull(status, "status");
        this.closedAt = closedAt;
        this.rejectionReason = rejectionReason;
        if ((status == CancellationInquiryStatus.WAITING) != (closedAt == null)
                || (status == CancellationInquiryStatus.REJECTED) != (rejectionReason != null)) {
            throw new IllegalArgumentException("상태와 처리 결과가 맞지 않습니다: " + status);
        }
    }

    /**
     * 등록한다.
     *
     * @param inquiredAt       문의 메일이 도착한 시각
     * @param errorDescription 관객이 겪었다고 한 오류
     * @param bookedAt         그 예매를 결제한 시각
     * @throws RuleViolationException 문의한 시각이 예매하기 전이거나 아직 오지 않았으면({@link BookingErrorCode#CANCELLATION_INQUIRY_TIME_INVALID})
     */
    public static CancellationInquiry register(long bookingId, Instant inquiredAt, String errorDescription, Instant bookedAt, Instant now) {
        if (inquiredAt.isBefore(bookedAt) || inquiredAt.isAfter(now)) {
            throw new RuleViolationException(BookingErrorCode.CANCELLATION_INQUIRY_TIME_INVALID,
                    "예매 건 " + bookingId + ", 예매 " + bookedAt + ", 문의 " + inquiredAt);
        }
        return new CancellationInquiry(null, bookingId, inquiredAt, errorDescription, now, CancellationInquiryStatus.WAITING, null, null);
    }

    /** 저장소에서 읽은 값으로 되살린다. */
    public static CancellationInquiry restore(long id, long bookingId, Instant inquiredAt, String errorDescription, Instant registeredAt,
            CancellationInquiryStatus status, Instant closedAt, String rejectionReason) {
        return new CancellationInquiry(id, bookingId, inquiredAt, errorDescription, registeredAt, status, closedAt, rejectionReason);
    }

    /** 대신 취소했다. */
    public void complete(Instant now) {
        close(CancellationInquiryStatus.CANCELLED, now);
    }

    /** 오류가 없었던 것으로 확인해 취소하지 않는다. */
    public void reject(String reason, Instant now) {
        close(CancellationInquiryStatus.REJECTED, now);
        rejectionReason = withinLength(reason);
    }

    private void close(CancellationInquiryStatus result, Instant now) {
        if (status != CancellationInquiryStatus.WAITING) {
            throw new RuleViolationException(BookingErrorCode.CANCELLATION_INQUIRY_ALREADY_CLOSED, "문의 " + id + ", 상태 " + status);
        }
        status = result;
        closedAt = Objects.requireNonNull(now, "now");
    }

    private static String withinLength(String text) {
        String stripped = text.strip();
        if (stripped.isEmpty() || stripped.length() > ProposedPolicy.ADMIN_ACTION_REASON_MAXIMUM_LENGTH) {
            throw new IllegalArgumentException("문의에 적는 글의 길이가 맞지 않습니다: " + stripped.length());
        }
        return stripped;
    }

    /** 저장 전이면 비어 있다. */
    public OptionalLong id() {
        return id == null ? OptionalLong.empty() : OptionalLong.of(id);
    }

    public long bookingId() {
        return bookingId;
    }

    public Instant inquiredAt() {
        return inquiredAt;
    }

    public String errorDescription() {
        return errorDescription;
    }

    public Instant registeredAt() {
        return registeredAt;
    }

    public CancellationInquiryStatus status() {
        return status;
    }

    public Optional<Instant> closedAt() {
        return Optional.ofNullable(closedAt);
    }

    public Optional<String> rejectionReason() {
        return Optional.ofNullable(rejectionReason);
    }
}
