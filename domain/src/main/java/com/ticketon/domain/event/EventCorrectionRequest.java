package com.ticketon.domain.event;

import com.ticketon.common.KoreanTime;
import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.policy.QuantityPolicy;
import com.ticketon.domain.policy.TimePolicy;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;

/**
 * 관리자가 주최자에게 보낸 수정 요청 한 건(docs/01 "수정 요청"). 주최자가 고치고 [수정 완료]를 누르면 관리자가 확인하고 끝낸다. 기한을 넘겨도 저절로
 * 바뀌는 것은 없다 — 페이지를 내릴지는 관리자가 정한다.
 */
public final class EventCorrectionRequest {

    private final Long id;
    private final long eventId;
    private final EventChangeHistoryTarget target;
    private final String content;
    private final LocalDate dueDate;
    private final Instant requestedAt;
    private EventCorrectionStatus status;
    private Instant fixedAt;
    private Instant closedAt;

    private EventCorrectionRequest(Long id, long eventId, EventChangeHistoryTarget target, String content, LocalDate dueDate, Instant requestedAt,
            EventCorrectionStatus status, Instant fixedAt, Instant closedAt) {
        this.id = id;
        this.eventId = eventId;
        this.target = Objects.requireNonNull(target, "target");
        this.content = content.strip();
        this.dueDate = Objects.requireNonNull(dueDate, "dueDate");
        this.requestedAt = Objects.requireNonNull(requestedAt, "requestedAt");
        this.status = Objects.requireNonNull(status, "status");
        this.fixedAt = fixedAt;
        this.closedAt = closedAt;
        if (this.content.isEmpty() || this.content.length() > QuantityPolicy.EVENT_CORRECTION_CONTENT_MAXIMUM_LENGTH) {
            throw new IllegalArgumentException("수정 요청 내용의 길이가 맞지 않습니다: " + this.content.length());
        }
        if (status.isOpen() == (closedAt != null) || (status == EventCorrectionStatus.REQUESTED && fixedAt != null)
                || (status == EventCorrectionStatus.FIXED && fixedAt == null)) {
            throw new IllegalArgumentException("상태와 시각이 맞지 않습니다: " + status);
        }
    }

    /**
     * 요청한다. 판매가 끝난 뒤에는 주최자가 고칠 수 없어 요청하지 않고 바로 페이지를 내린다.
     *
     * @param eventStatus 지금 행사 상태
     * @param target      고칠 곳
     * @param dueDate     기한(그날까지)
     * @throws RuleViolationException 주최자가 고칠 수 없는 행사면({@link EventErrorCode#CORRECTION_NOT_POSSIBLE}), 기한이 지난 날이면
     *                                ({@link EventErrorCode#CORRECTION_DUE_DATE_IN_PAST})
     */
    public static EventCorrectionRequest request(long eventId, EventStatus eventStatus, EventChangeHistoryTarget target, String content,
            LocalDate dueDate, Instant now) {
        if (!isPossibleIn(eventStatus)) {
            throw new RuleViolationException(EventErrorCode.CORRECTION_NOT_POSSIBLE, "행사 " + eventId + ", 상태 " + eventStatus);
        }
        if (dueDate.isBefore(KoreanTime.toDate(now))) {
            throw new RuleViolationException(EventErrorCode.CORRECTION_DUE_DATE_IN_PAST, "기한 " + dueDate);
        }
        return new EventCorrectionRequest(null, eventId, target, content, dueDate, now, EventCorrectionStatus.REQUESTED, null, null);
    }

    /** 주최자가 제목이나 소개를 고칠 수 있는 상태의 공개된 행사인지. */
    public static boolean isPossibleIn(EventStatus eventStatus) {
        return switch (eventStatus) {
            case AWAITING_OPEN, ON_SALE, SALES_PAUSED -> true;
            case DRAFT, SALES_CLOSED, ENDED, SETTLED, CANCELLED -> false;
        };
    }

    /** 기한을 따로 정하지 않았을 때 — 요청한 날부터 3일 뒤다. */
    public static LocalDate defaultDueDate(Instant now) {
        return KoreanTime.toDate(now).plus(TimePolicy.DEFAULT_CORRECTION_REQUEST_DEADLINE);
    }

    /** 저장소에서 읽은 값으로 되살린다. */
    public static EventCorrectionRequest restore(long id, long eventId, EventChangeHistoryTarget target, String content, LocalDate dueDate,
            Instant requestedAt, EventCorrectionStatus status, Instant fixedAt, Instant closedAt) {
        return new EventCorrectionRequest(id, eventId, target, content, dueDate, requestedAt, status, fixedAt, closedAt);
    }

    /** 주최자의 [수정 완료]. @throws RuleViolationException 고치기를 기다리는 요청이 아니면({@link EventErrorCode#CORRECTION_NOT_AWAITED}) */
    public void fix(Instant now) {
        if (status != EventCorrectionStatus.REQUESTED) {
            throw new RuleViolationException(EventErrorCode.CORRECTION_NOT_AWAITED, "수정 요청 " + id + ", 상태 " + status);
        }
        status = EventCorrectionStatus.FIXED;
        fixedAt = Objects.requireNonNull(now, "now");
    }

    /** 고쳐진 것을 확인하고 끝낸다. 주최자가 [수정 완료]를 누르지 않았어도 고쳐져 있으면 끝낼 수 있다. */
    public void confirm(Instant now) {
        end(EventCorrectionStatus.CONFIRMED, now);
    }

    /** 덜 고쳐져 새 요청을 보내려고 이 요청을 끝낸다. */
    public void endToRequestAgain(Instant now) {
        end(EventCorrectionStatus.REQUESTED_AGAIN, now);
    }

    private void end(EventCorrectionStatus ended, Instant now) {
        if (!status.isOpen()) {
            throw new RuleViolationException(EventErrorCode.CORRECTION_ALREADY_CLOSED, "수정 요청 " + id + ", 상태 " + status);
        }
        status = ended;
        closedAt = Objects.requireNonNull(now, "now");
    }

    /** 기한이 지났는데 아직 고치지 않았는지. 기한 날까지는 지나지 않은 것이다. */
    public boolean isOverdue(LocalDate today) {
        return status == EventCorrectionStatus.REQUESTED && today.isAfter(dueDate);
    }

    /** 저장 전이면 비어 있다. */
    public OptionalLong id() {
        return id == null ? OptionalLong.empty() : OptionalLong.of(id);
    }

    public long eventId() {
        return eventId;
    }

    public EventChangeHistoryTarget target() {
        return target;
    }

    public String content() {
        return content;
    }

    public LocalDate dueDate() {
        return dueDate;
    }

    public Instant requestedAt() {
        return requestedAt;
    }

    public EventCorrectionStatus status() {
        return status;
    }

    public Optional<Instant> fixedAt() {
        return Optional.ofNullable(fixedAt);
    }

    public Optional<Instant> closedAt() {
        return Optional.ofNullable(closedAt);
    }
}
