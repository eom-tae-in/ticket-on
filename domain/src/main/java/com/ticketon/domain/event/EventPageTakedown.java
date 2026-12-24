package com.ticketon.domain.event;

import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.policy.ProposedPolicy;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;

/**
 * 관리자가 행사 페이지를 내린 한 번(docs/01 "행사 페이지 내리기"). 행사 하나의 페이지만 숨긴다 — 산 표는 그대로 유효하고 환불하지 않는다. 판매를 멈추는
 * 일은 {@link Event#holdSales}가 한다. 다시 올려도 이력으로 남는다.
 */
public final class EventPageTakedown {

    private final Long id;
    private final long eventId;
    private final String reason;
    private final Instant takenDownAt;
    private Instant restoredAt;

    private EventPageTakedown(Long id, long eventId, String reason, Instant takenDownAt, Instant restoredAt) {
        this.id = id;
        this.eventId = eventId;
        this.reason = reason.strip();
        this.takenDownAt = Objects.requireNonNull(takenDownAt, "takenDownAt");
        this.restoredAt = restoredAt;
        if (this.reason.isEmpty() || this.reason.length() > ProposedPolicy.ADMIN_ACTION_REASON_MAXIMUM_LENGTH) {
            throw new IllegalArgumentException("페이지를 내린 사유의 길이가 맞지 않습니다: " + this.reason.length());
        }
    }

    /**
     * 내린다. 이미 내려가 있는지는 유스케이스가 행사 줄을 잠그고 먼저 본다.
     *
     * @param reason 주최자에게 알리는 사유
     * @throws RuleViolationException 공개한 적 없는 작성 중 행사면({@link EventErrorCode#EVENT_PAGE_NOT_PUBLISHED})
     */
    public static EventPageTakedown takeDown(long eventId, EventStatus eventStatus, String reason, Instant now) {
        if (eventStatus == EventStatus.DRAFT) {
            throw new RuleViolationException(EventErrorCode.EVENT_PAGE_NOT_PUBLISHED, "행사 " + eventId);
        }
        return new EventPageTakedown(null, eventId, reason, now, null);
    }

    /** 저장소에서 읽은 값으로 되살린다. */
    public static EventPageTakedown restore(long id, long eventId, String reason, Instant takenDownAt, Instant restoredAt) {
        return new EventPageTakedown(id, eventId, reason, takenDownAt, restoredAt);
    }

    /** 페이지를 다시 올린다. 판매는 저절로 열리지 않는다. */
    public void putBack(Instant now) {
        if (restoredAt != null) {
            throw new IllegalStateException("이미 다시 올린 페이지입니다: 행사 " + eventId);
        }
        restoredAt = Objects.requireNonNull(now, "now");
    }

    /** 저장 전이면 비어 있다. */
    public OptionalLong id() {
        return id == null ? OptionalLong.empty() : OptionalLong.of(id);
    }

    public long eventId() {
        return eventId;
    }

    public String reason() {
        return reason;
    }

    public Instant takenDownAt() {
        return takenDownAt;
    }

    /** 아직 내려가 있으면 비어 있다. */
    public Optional<Instant> restoredAt() {
        return Optional.ofNullable(restoredAt);
    }
}
