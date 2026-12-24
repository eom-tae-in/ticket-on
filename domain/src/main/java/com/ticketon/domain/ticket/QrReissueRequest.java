package com.ticketon.domain.ticket;

import com.ticketon.domain.error.ConflictException;
import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.organizer.RejectionReason;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;

/**
 * QR 재발행 신청 — <b>신청은 산 관객, 처리는 관리자</b>다(docs/07 "QR 재발행"). 관객이 직접 재발행하면 실수나 장난으로 일행의 QR을 무효로 만들 수
 * 있다(docs/99 B). 한 예매 건에서 여러 장을 함께 신청할 수 있고, 관리자가 그 가운데 바꿀 것을 고른다.
 * <p>
 * 신청만으로는 QR이 바뀌지 않는다. 저장소에서 다시 읽을 때는 {@link #restore}를 쓴다. 현재 시각은 인자로 받는다.
 */
public final class QrReissueRequest {

    private final Long id;
    private final long eventId;
    private final long bookingId;
    private final long audienceAccountId;
    private final List<Long> ticketIds;
    private final QrReissueReason reason;
    private final Instant requestedAt;
    private QrReissueStatus status;
    private Instant reviewedAt;
    private RejectionReason rejectionReason;
    private Set<Long> reissuedTicketIds;

    private QrReissueRequest(Long id, long eventId, long bookingId, long audienceAccountId, List<Long> ticketIds, QrReissueReason reason,
            Instant requestedAt, QrReissueStatus status, Instant reviewedAt, RejectionReason rejectionReason, Set<Long> reissuedTicketIds) {
        this.id = id;
        this.eventId = eventId;
        this.bookingId = bookingId;
        this.audienceAccountId = audienceAccountId;
        this.ticketIds = List.copyOf(ticketIds);
        this.reason = Objects.requireNonNull(reason, "reason");
        this.requestedAt = Objects.requireNonNull(requestedAt, "requestedAt");
        this.status = Objects.requireNonNull(status, "status");
        this.reviewedAt = reviewedAt;
        this.rejectionReason = rejectionReason;
        this.reissuedTicketIds = Set.copyOf(reissuedTicketIds);
        if (this.ticketIds.isEmpty() || new HashSet<>(this.ticketIds).size() != this.ticketIds.size()) {
            throw new IllegalArgumentException("재발행할 티켓은 겹치지 않게 하나 이상이어야 합니다: " + ticketIds);
        }
        if ((status == QrReissueStatus.REQUESTED) != (reviewedAt == null) || (status == QrReissueStatus.REJECTED) != (rejectionReason != null)
                || (status == QrReissueStatus.REISSUED) == this.reissuedTicketIds.isEmpty()
                || !this.ticketIds.containsAll(this.reissuedTicketIds)) {
            throw new IllegalArgumentException("상태와 처리 결과가 맞지 않습니다: " + status);
        }
    }

    /**
     * 신청한다. 산 사람인지, QR이 있는 티켓인지, 이미 신청한 티켓인지는 유스케이스가 티켓을 잠그고 먼저 본다.
     *
     * @param ticketIds 재발행할 티켓 — 한 예매 건의 것
     */
    public static QrReissueRequest submit(long eventId, long bookingId, long audienceAccountId, List<Long> ticketIds, QrReissueReason reason,
            Instant now) {
        return new QrReissueRequest(null, eventId, bookingId, audienceAccountId, ticketIds, reason, now, QrReissueStatus.REQUESTED, null, null,
                Set.of());
    }

    /**
     * 저장소에서 읽은 값으로 되살린다.
     *
     * @param reviewedAt        처리한 시각. 기다리는 중이면 null
     * @param rejectionReason   반려 사유. 반려가 아니면 null
     * @param reissuedTicketIds 열쇠를 바꾼 티켓
     */
    public static QrReissueRequest restore(long id, long eventId, long bookingId, long audienceAccountId, List<Long> ticketIds,
            QrReissueReason reason, Instant requestedAt, QrReissueStatus status, Instant reviewedAt, RejectionReason rejectionReason,
            Set<Long> reissuedTicketIds) {
        return new QrReissueRequest(id, eventId, bookingId, audienceAccountId, ticketIds, reason, requestedAt, status, reviewedAt, rejectionReason,
                reissuedTicketIds);
    }

    /**
     * 관리자가 고른 티켓의 열쇠를 바꾸기로 했다. 열쇠는 {@link Ticket#reissueKey}가 바꾼다.
     *
     * @param chosenTicketIds 신청한 티켓 가운데 바꿀 것, 하나 이상
     * @throws RuleViolationException 이미 처리한 신청이면({@link TicketErrorCode#QR_REISSUE_ALREADY_REVIEWED})
     * @throws ConflictException      신청하지 않은 티켓이 있으면({@link TicketErrorCode#QR_REISSUE_CHOICE_OUTDATED})
     */
    public void reissue(Set<Long> chosenTicketIds, Instant now) {
        requireRequested();
        if (chosenTicketIds.isEmpty() || !ticketIds.containsAll(chosenTicketIds)) {
            throw new ConflictException(TicketErrorCode.QR_REISSUE_CHOICE_OUTDATED, "신청 " + id + "의 티켓 " + ticketIds + ", 고른 것 " + chosenTicketIds);
        }
        status = QrReissueStatus.REISSUED;
        reviewedAt = now;
        reissuedTicketIds = Set.copyOf(chosenTicketIds);
    }

    /** @throws RuleViolationException 이미 처리한 신청이면({@link TicketErrorCode#QR_REISSUE_ALREADY_REVIEWED}) */
    public void reject(RejectionReason reason, Instant now) {
        requireRequested();
        status = QrReissueStatus.REJECTED;
        reviewedAt = now;
        rejectionReason = Objects.requireNonNull(reason, "reason");
    }

    private void requireRequested() {
        if (status != QrReissueStatus.REQUESTED) {
            throw new RuleViolationException(TicketErrorCode.QR_REISSUE_ALREADY_REVIEWED, "QR 재발행 신청 " + id + ", 상태 " + status);
        }
    }

    /** 저장 전이면 비어 있다. */
    public OptionalLong id() {
        return id == null ? OptionalLong.empty() : OptionalLong.of(id);
    }

    public long eventId() {
        return eventId;
    }

    public long bookingId() {
        return bookingId;
    }

    /** 신청한 관객 — 예매 건을 산 사람이다. */
    public long audienceAccountId() {
        return audienceAccountId;
    }

    public List<Long> ticketIds() {
        return ticketIds;
    }

    public QrReissueReason reason() {
        return reason;
    }

    public Instant requestedAt() {
        return requestedAt;
    }

    public QrReissueStatus status() {
        return status;
    }

    public Optional<Instant> reviewedAt() {
        return Optional.ofNullable(reviewedAt);
    }

    public Optional<RejectionReason> rejectionReason() {
        return Optional.ofNullable(rejectionReason);
    }

    /** 열쇠를 바꾼 티켓. 재발행하지 않았으면 비어 있다. */
    public Set<Long> reissuedTicketIds() {
        return reissuedTicketIds;
    }
}
