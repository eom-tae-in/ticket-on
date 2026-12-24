package com.ticketon.domain.settlement;

import com.ticketon.common.KoreanTime;
import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.pricing.Money;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;

/**
 * 주최자 미수금 — 정산액이 마이너스인 행사에서 우리가 관객에게 먼저 돌려준 돈(docs/11 "정산액이 마이너스인 경우"). 다음 정산에서 저절로 빼거나, 주최자가
 * 직접 내면 관리자가 납부를 확인해 닫는다.
 */
public final class OrganizerReceivable {

    private final Long id;
    private final long organizerId;
    private final long eventId;
    private final Money amount;
    private final Instant arisenAt;
    private ReceivableStatus status;
    private Instant closedAt;
    private Long deductedEventId;
    private LocalDate paidOn;

    private OrganizerReceivable(Long id, long organizerId, long eventId, Money amount, Instant arisenAt, ReceivableStatus status,
            Instant closedAt, Long deductedEventId, LocalDate paidOn) {
        if (amount.isZero()) {
            throw new IllegalArgumentException("미수금은 1원 이상입니다: 행사 " + eventId);
        }
        this.id = id;
        this.organizerId = organizerId;
        this.eventId = eventId;
        this.amount = amount;
        this.arisenAt = Objects.requireNonNull(arisenAt, "arisenAt");
        this.status = Objects.requireNonNull(status, "status");
        this.closedAt = closedAt;
        this.deductedEventId = deductedEventId;
        this.paidOn = paidOn;
    }

    static OrganizerReceivable arise(long organizerId, long eventId, Money amount, Instant now) {
        return new OrganizerReceivable(null, organizerId, eventId, amount, now, ReceivableStatus.OPEN, null, null, null);
    }

    /** 저장소에서 읽은 값으로 되살린다. */
    public static OrganizerReceivable restore(long id, long organizerId, long eventId, Money amount, Instant arisenAt, ReceivableStatus status,
            Instant closedAt, Long deductedEventId, LocalDate paidOn) {
        return new OrganizerReceivable(id, organizerId, eventId, amount, arisenAt, status, closedAt, deductedEventId, paidOn);
    }

    /** 미수금들의 합. */
    public static Money totalOf(Collection<OrganizerReceivable> receivables) {
        return Money.sum(receivables.stream().map(OrganizerReceivable::amount).toList());
    }

    void deduct(long settledEventId, Instant now) {
        close(ReceivableStatus.DEDUCTED, now);
        deductedEventId = settledEventId;
    }

    /**
     * 주최자가 직접 낸 것을 확인한다.
     *
     * @param paidDate 입금일
     * @throws RuleViolationException 이미 닫힌 미수금이면({@link SettlementErrorCode#RECEIVABLE_ALREADY_CLOSED}), 입금일이 미수금이 생긴 날보다
     *                                앞이거나 오늘보다 뒤면({@link SettlementErrorCode#RECEIVABLE_PAID_ON_OUT_OF_RANGE})
     */
    public void confirmPayment(LocalDate paidDate, Instant now) {
        if (status == ReceivableStatus.OPEN
                && (paidDate.isBefore(KoreanTime.toDate(arisenAt)) || paidDate.isAfter(KoreanTime.toDate(now)))) {
            throw new RuleViolationException(SettlementErrorCode.RECEIVABLE_PAID_ON_OUT_OF_RANGE, "미수금 " + id + ", 입금일 " + paidDate);
        }
        close(ReceivableStatus.PAID, now);
        paidOn = paidDate;
    }

    private void close(ReceivableStatus closed, Instant now) {
        if (status != ReceivableStatus.OPEN) {
            throw new RuleViolationException(SettlementErrorCode.RECEIVABLE_ALREADY_CLOSED, "미수금 " + id + " — " + status);
        }
        status = closed;
        closedAt = Objects.requireNonNull(now, "now");
    }

    public OptionalLong id() {
        return id == null ? OptionalLong.empty() : OptionalLong.of(id);
    }

    public long organizerId() {
        return organizerId;
    }

    /** 이 미수금이 생긴 행사. */
    public long eventId() {
        return eventId;
    }

    public Money amount() {
        return amount;
    }

    public Instant arisenAt() {
        return arisenAt;
    }

    public ReceivableStatus status() {
        return status;
    }

    /** 닫은 시각. 아직 받지 못했으면 비어 있다. */
    public Optional<Instant> closedAt() {
        return Optional.ofNullable(closedAt);
    }

    /** 이 미수금을 뺀 정산의 행사. */
    public OptionalLong deductedEventId() {
        return deductedEventId == null ? OptionalLong.empty() : OptionalLong.of(deductedEventId);
    }

    /** 관리자가 확인한 입금일. */
    public Optional<LocalDate> paidOn() {
        return Optional.ofNullable(paidOn);
    }
}
