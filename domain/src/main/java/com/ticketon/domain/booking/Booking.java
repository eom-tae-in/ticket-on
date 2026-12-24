package com.ticketon.domain.booking;

import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.pricing.Money;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 예매 건 — 무엇을, 어느 자리로, 얼마에 사려는지의 기록이다. <b>결제창을 열기 전에 만든다</b>(docs/06 "결제창을 열기 전에 예매 건을 먼저
 * 만듭니다") — 승인은 났는데 우리 쪽에 기록이 없는 일을 막는다.
 * <p>
 * <b>결제를 요청할 때마다 새로 만든다.</b> 실패하거나 결제창을 닫은 뒤 다시 결제하면 앞의 예매 건은 {@link BookingPaymentStatus#FAILED}로 끝나고 새
 * 예매 건이 생긴다. 주문 id(예매번호)가 결제 시도마다 하나라 결제 업체에 조회한 결과가 어느 시도의 것인지 헷갈리지 않고, 예전 결제창에서 늦게 결제해도
 * 끝난 예매 건이라 승인하지 않는다.
 * <p>
 * <b>변경의 새 결제도 예매 건 하나다</b>({@link #replacement}) — 결제 업체에는 따로 승인받는 결제라 주문 id와 결제 열쇠, 결제 상태를 따로 갖는다. 새 티켓은
 * 바꾼 예매 건에 이어서 발급하므로 이 예매 건에는 티켓이 없고, 관객에게도 따로 보이지 않는다.
 * <p>
 * 취소는 여기 적지 않는다 — 티켓마다 취소 시각과 사유가 있다. 저장소에서 다시 읽을 때는 {@link #restore}를 쓴다. 현재 시각은 인자로 받는다.
 */
public final class Booking {

    private final Long id;
    private final BookingNumber number;
    private final long eventId;
    private final long audienceAccountId;
    private final long seatHoldId;
    private final Long bundleProductId;
    private final BookerAgeGroup ageGroup;
    private final List<BookedTicket> tickets;
    private final Set<BookingConsentItem> consents;
    private final Instant requestedAt;
    private final TicketReplacement replacement;
    private BookingPaymentStatus status;
    private BookingPaymentFailure failure;
    private ApprovalRequest approvalRequest;
    private Instant paidAt;

    private Booking(Long id, BookingNumber number, long eventId, long audienceAccountId, long seatHoldId, Long bundleProductId,
            BookerAgeGroup ageGroup, List<BookedTicket> tickets, Set<BookingConsentItem> consents, Instant requestedAt,
            BookingPaymentStatus status, BookingPaymentFailure failure, ApprovalRequest approvalRequest, Instant paidAt,
            TicketReplacement replacement) {
        this.id = id;
        this.number = Objects.requireNonNull(number, "number");
        this.eventId = eventId;
        this.audienceAccountId = audienceAccountId;
        this.seatHoldId = seatHoldId;
        this.bundleProductId = bundleProductId;
        this.ageGroup = Objects.requireNonNull(ageGroup, "ageGroup");
        this.tickets = List.copyOf(tickets);
        this.consents = Set.copyOf(consents);
        this.requestedAt = Objects.requireNonNull(requestedAt, "requestedAt");
        this.status = Objects.requireNonNull(status, "status");
        this.failure = failure;
        this.approvalRequest = approvalRequest;
        this.paidAt = paidAt;
        this.replacement = replacement;
        if (this.tickets.isEmpty()) {
            throw new IllegalArgumentException("예매 건에는 티켓이 하나 이상 있습니다");
        }
        if (amount().isZero()) {
            throw new IllegalArgumentException("0원은 결제할 수 없습니다");
        }
        if ((status == BookingPaymentStatus.FAILED) != (failure != null)) {
            throw new IllegalArgumentException("실패한 까닭은 결제 실패에만 있습니다: " + status + ", " + failure);
        }
        if ((status == BookingPaymentStatus.PAID) != (paidAt != null)) {
            throw new IllegalArgumentException("결제한 시각은 결제 완료에만 있습니다: " + status + ", " + paidAt);
        }
        if (approvalRequest == null && (status == BookingPaymentStatus.NEEDS_CONFIRMATION || status == BookingPaymentStatus.PAID)) {
            throw new IllegalArgumentException("승인을 요청하지 않은 예매 건입니다: " + status);
        }
    }

    /**
     * 결제창을 열기 직전 — 결제 대기 예매 건을 만든다. 확인을 모두 받았는지는 {@link BookingConsents#requireAllIn}이 먼저 본다.
     *
     * @param hold     결제창을 연 선점. 변경이면 바꿀 티켓도 이 선점이 갖고 있다
     * @param tickets  티켓 순번대로
     * @param consents 받은 확인
     */
    public static Booking request(BookingNumber number, SeatHold hold, BookerAgeGroup ageGroup, List<BookedTicket> tickets,
            Set<BookingConsentItem> consents, Instant now) {
        return new Booking(null, number, hold.eventId(), hold.audienceAccountId(), hold.id().orElseThrow(),
                hold.bundleProductId().isPresent() ? hold.bundleProductId().getAsLong() : null, ageGroup, tickets, consents, now,
                BookingPaymentStatus.AWAITING_PAYMENT, null, null, null, hold.replacement().orElse(null));
    }

    /**
     * 저장소에서 읽은 값으로 예매 건을 되살린다.
     *
     * @param bundleProductId 묶음권이면 그 상품. 아니면 null
     * @param failure         결제 실패면 그 까닭. 아니면 null
     * @param replacement     변경의 새 결제면 바꿀 티켓. 새 예매면 null
     */
    public static Booking restore(long id, BookingNumber number, long eventId, long audienceAccountId, long seatHoldId, Long bundleProductId,
            BookerAgeGroup ageGroup, List<BookedTicket> tickets, Set<BookingConsentItem> consents, Instant requestedAt,
            BookingPaymentStatus status, BookingPaymentFailure failure, ApprovalRequest approvalRequest, Instant paidAt,
            TicketReplacement replacement) {
        if (id < 1) {
            throw new IllegalArgumentException("예매 건 id는 1 이상이어야 합니다: " + id);
        }
        return new Booking(id, number, eventId, audienceAccountId, seatHoldId, bundleProductId, ageGroup, tickets, consents, requestedAt,
                status, failure, approvalRequest, paidAt, replacement);
    }

    /**
     * 승인을 요청한다 — 요청하기 전에 저장해 두면 서버가 도중에 멈춰도 결과를 찾아볼 수 있다. 결과를 받을 때까지는 확인 필요다.
     *
     * @param paymentKey 결제창이 돌려준 결제 열쇠
     * @param paid       관객이 결제창에서 인증한 금액
     * @throws RuleViolationException 금액이 이 예매 건과 다르면({@link BookingErrorCode#PAYMENT_AMOUNT_MISMATCH})
     * @throws IllegalStateException  결제 대기가 아니면
     */
    public void requestApproval(String paymentKey, Money paid, Instant now) {
        requireStatus(BookingPaymentStatus.AWAITING_PAYMENT);
        if (!amount().equals(paid)) {
            throw new RuleViolationException(BookingErrorCode.PAYMENT_AMOUNT_MISMATCH,
                    "예매 건 " + id + ", 예매 " + amount() + ", 결제창 " + paid);
        }
        approvalRequest = new ApprovalRequest(paymentKey, now);
        status = BookingPaymentStatus.NEEDS_CONFIRMATION;
    }

    /** 승인됐다. */
    public void confirmPaid(Instant now) {
        requireStatus(BookingPaymentStatus.NEEDS_CONFIRMATION);
        paidAt = Objects.requireNonNull(now, "now");
        status = BookingPaymentStatus.PAID;
    }

    /** 승인을 요청한 뒤 답을 기다린 지 이만큼 됐는지. */
    public boolean hasWaitedForApproval(Duration period, Instant now) {
        return approvalRequest != null && !now.isBefore(approvalRequest.requestedAt().plus(period));
    }

    private void requireStatus(BookingPaymentStatus required) {
        if (status != required) {
            throw new IllegalStateException("결제 상태가 " + required + "여야 합니다: 예매 건 " + id + ", " + status);
        }
    }

    /**
     * 돈이 빠져나가지 않고 끝났다. 자리와 쿠폰은 부르는 쪽이 같은 트랜잭션에서 정리한다.
     *
     * @throws IllegalStateException 이미 끝난 예매 건이면
     */
    public void fail(BookingPaymentFailure reason) {
        if (isSettled()) {
            throw new IllegalStateException("이미 끝난 결제입니다: 예매 건 " + id + ", " + status);
        }
        status = BookingPaymentStatus.FAILED;
        failure = Objects.requireNonNull(reason, "reason");
    }

    /** 결제가 끝났는지 — 완료됐거나 실패했다. */
    public boolean isSettled() {
        return status == BookingPaymentStatus.PAID || status == BookingPaymentStatus.FAILED;
    }

    /** 결제할 금액 — 티켓 가격의 합계. */
    public Money amount() {
        return Money.sum(tickets.stream().map(ticket -> ticket.price().price()).toList());
    }

    /** 저장 전이면 비어 있다. */
    public OptionalLong id() {
        return id == null ? OptionalLong.empty() : OptionalLong.of(id);
    }

    public BookingNumber number() {
        return number;
    }

    public long eventId() {
        return eventId;
    }

    public long audienceAccountId() {
        return audienceAccountId;
    }

    public long seatHoldId() {
        return seatHoldId;
    }

    /** 묶음권이면 그 상품. */
    public OptionalLong bundleProductId() {
        return bundleProductId == null ? OptionalLong.empty() : OptionalLong.of(bundleProductId);
    }

    /** 변경의 새 결제면 바꿀 티켓. 새 예매면 비어 있다. */
    public Optional<TicketReplacement> replacement() {
        return Optional.ofNullable(replacement);
    }

    public BookerAgeGroup ageGroup() {
        return ageGroup;
    }

    /** 사려는 티켓이 가리키는 회차 — 겹치지 않게. */
    public Set<Long> sessionIds() {
        return tickets.stream().flatMap(ticket -> ticket.sessions().stream()).map(session -> session.sessionId()).collect(Collectors.toSet());
    }

    /** 사려는 티켓 — 티켓 순번대로. */
    public List<BookedTicket> tickets() {
        return tickets;
    }

    /** 받은 확인. */
    public Set<BookingConsentItem> consents() {
        return consents;
    }

    /** 결제를 요청한 시각 — 확인을 받은 시각이기도 하다. */
    public Instant requestedAt() {
        return requestedAt;
    }

    public BookingPaymentStatus status() {
        return status;
    }

    /** 결제 실패면 그 까닭. */
    public Optional<BookingPaymentFailure> failure() {
        return Optional.ofNullable(failure);
    }

    /** 승인을 요청한 적이 없으면 비어 있다. */
    public Optional<ApprovalRequest> approvalRequest() {
        return Optional.ofNullable(approvalRequest);
    }

    /** 결제를 마치지 않았으면 비어 있다. */
    public Optional<Instant> paidAt() {
        return Optional.ofNullable(paidAt);
    }

    /**
     * 승인 요청.
     *
     * @param paymentKey  결제 업체의 결제 열쇠 — 환불할 때도 쓴다
     * @param requestedAt 요청한 시각
     */
    public record ApprovalRequest(String paymentKey, Instant requestedAt) {

        public ApprovalRequest {
            Objects.requireNonNull(requestedAt, "requestedAt");
            if (paymentKey == null || paymentKey.isBlank()) {
                throw new IllegalArgumentException("결제 열쇠가 비어 있습니다");
            }
        }
    }
}
