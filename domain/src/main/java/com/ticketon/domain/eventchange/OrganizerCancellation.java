package com.ticketon.domain.eventchange;

import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.pricing.Money;
import com.ticketon.domain.ticket.TicketCancellationReason;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;

/**
 * 주최자 취소 이력 한 건 — 회차 취소 · 행사 취소 · 공연 중단을 한 번 처리할 때마다 하나다. 주최자에게 남고 <b>관리자만 본다</b>. 관객에게는 공개하지
 * 않는다(docs/04 "행사 취소"). 불가항력으로 보류한 배상도 여기에 딸려 관리자의 확인을 기다린다.
 */
public final class OrganizerCancellation {

    private final Long id;
    private final long eventId;
    private final List<Long> sessionIds;
    private final TicketCancellationReason reason;
    private final CancellationCause cause;
    private final CancellationInitiator initiator;
    private final ForceMajeureExplanation explanation;
    private final Instant occurredAt;
    private final List<HeldCompensation> heldCompensations;
    private CompensationDecision decision;
    private Instant decidedAt;

    private OrganizerCancellation(Long id, long eventId, List<Long> sessionIds, TicketCancellationReason reason, CancellationCause cause,
            CancellationInitiator initiator, ForceMajeureExplanation explanation, Instant occurredAt, List<HeldCompensation> heldCompensations,
            CompensationDecision decision, Instant decidedAt) {
        this.id = id;
        this.eventId = eventId;
        this.sessionIds = List.copyOf(sessionIds);
        this.reason = Objects.requireNonNull(reason, "reason");
        this.cause = Objects.requireNonNull(cause, "cause");
        this.initiator = Objects.requireNonNull(initiator, "initiator");
        this.explanation = explanation;
        this.occurredAt = Objects.requireNonNull(occurredAt, "occurredAt");
        this.heldCompensations = List.copyOf(heldCompensations);
        this.decision = Objects.requireNonNull(decision, "decision");
        this.decidedAt = decidedAt;
    }

    /**
     * 방금 처리한 취소를 남긴다. 보류한 배상이 있으면 관리자의 확인을 기다린다.
     *
     * @param explanation       불가항력의 까닭. 주최자 사정이면 null
     * @param heldCompensations 보류한 배상. 없으면 빈 목록
     */
    public static OrganizerCancellation record(SessionCancellation cancellation, long eventId, CancellationInitiator initiator,
            ForceMajeureExplanation explanation, List<HeldCompensation> heldCompensations, Instant now) {
        return new OrganizerCancellation(null, eventId, cancellation.sessionIds().stream().sorted().toList(), cancellation.reason(),
                cancellation.cause(), initiator, explanation, now, heldCompensations,
                heldCompensations.isEmpty() ? CompensationDecision.NOTHING_HELD : CompensationDecision.AWAITING, null);
    }

    /** 저장소에서 읽은 값으로 되살린다. */
    public static OrganizerCancellation restore(long id, long eventId, List<Long> sessionIds, TicketCancellationReason reason,
            CancellationCause cause, CancellationInitiator initiator, ForceMajeureExplanation explanation, Instant occurredAt,
            List<HeldCompensation> heldCompensations, CompensationDecision decision, Instant decidedAt) {
        return new OrganizerCancellation(id, eventId, sessionIds, reason, cause, initiator, explanation, occurredAt, heldCompensations, decision,
                decidedAt);
    }

    /**
     * 불가항력으로 인정해 배상을 면제한다.
     *
     * @throws RuleViolationException 기다리는 배상이 없으면({@link EventChangeErrorCode#COMPENSATION_ALREADY_DECIDED})
     */
    public void exempt(Instant now) {
        decide(CompensationDecision.EXEMPTED, now);
    }

    /**
     * 불가항력이 아니라고 보아 배상한다. 보류한 줄을 예매 건의 내역에 남기는 것은 부르는 쪽이 한다.
     *
     * @throws RuleViolationException 기다리는 배상이 없으면({@link EventChangeErrorCode#COMPENSATION_ALREADY_DECIDED})
     */
    public void pay(Instant now) {
        decide(CompensationDecision.PAID, now);
    }

    private void decide(CompensationDecision made, Instant now) {
        if (decision != CompensationDecision.AWAITING) {
            throw new RuleViolationException(EventChangeErrorCode.COMPENSATION_ALREADY_DECIDED, "취소 " + id + " — " + decision);
        }
        decision = made;
        decidedAt = Objects.requireNonNull(now, "now");
    }

    public OptionalLong id() {
        return id == null ? OptionalLong.empty() : OptionalLong.of(id);
    }

    public long eventId() {
        return eventId;
    }

    public List<Long> sessionIds() {
        return sessionIds;
    }

    public TicketCancellationReason reason() {
        return reason;
    }

    public CancellationCause cause() {
        return cause;
    }

    public CancellationInitiator initiator() {
        return initiator;
    }

    /** 불가항력의 까닭. 주최자 사정이면 비어 있다. */
    public Optional<ForceMajeureExplanation> explanation() {
        return Optional.ofNullable(explanation);
    }

    public Instant occurredAt() {
        return occurredAt;
    }

    /** 보류했던 배상 — 정한 뒤에도 남는다. */
    public List<HeldCompensation> heldCompensations() {
        return heldCompensations;
    }

    public Money heldTotal() {
        return Money.sum(heldCompensations.stream().map(HeldCompensation::amount).toList());
    }

    public CompensationDecision decision() {
        return decision;
    }

    /** 관리자가 정한 시각. 정하지 않았으면 비어 있다. */
    public Optional<Instant> decidedAt() {
        return Optional.ofNullable(decidedAt);
    }
}
