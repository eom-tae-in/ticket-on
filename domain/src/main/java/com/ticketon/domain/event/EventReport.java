package com.ticketon.domain.event;

import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.policy.ProposedPolicy;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;

/**
 * 관객이 행사를 신고한 한 건(docs/01 "신고"). 신고자에게는 접수와 결과 한 줄을 알리고, 주최자에게는 접수를 알리지 않는다. 관리자는 한 행사의 기다리는
 * 신고를 한 번에 보고 함께 닫는다.
 */
public final class EventReport {

    private final Long id;
    private final long eventId;
    private final long audienceAccountId;
    private final EventReportReason reason;
    private final String content;
    private final Instant receivedAt;
    private EventReportStatus status;
    private Instant closedAt;

    private EventReport(Long id, long eventId, long audienceAccountId, EventReportReason reason, String content, Instant receivedAt,
            EventReportStatus status, Instant closedAt) {
        this.id = id;
        this.eventId = eventId;
        this.audienceAccountId = audienceAccountId;
        this.reason = Objects.requireNonNull(reason, "reason");
        this.content = content == null || content.isBlank() ? null : content.strip();
        this.receivedAt = Objects.requireNonNull(receivedAt, "receivedAt");
        this.status = Objects.requireNonNull(status, "status");
        this.closedAt = closedAt;
        if (this.content != null && this.content.length() > ProposedPolicy.EVENT_REPORT_CONTENT_MAXIMUM_LENGTH) {
            throw new IllegalArgumentException("신고 내용이 너무 깁니다: " + this.content.length());
        }
        if (status.isClosed() != (closedAt != null)) {
            throw new IllegalArgumentException("상태와 닫은 시각이 맞지 않습니다: " + status);
        }
    }

    /** @param content 직접 적은 내용. 적지 않았으면 null이거나 비어 있다 */
    public static EventReport receive(long eventId, long audienceAccountId, EventReportReason reason, String content, Instant now) {
        return new EventReport(null, eventId, audienceAccountId, reason, content, now, EventReportStatus.RECEIVED, null);
    }

    /** 저장소에서 읽은 값으로 되살린다. */
    public static EventReport restore(long id, long eventId, long audienceAccountId, EventReportReason reason, String content, Instant receivedAt,
            EventReportStatus status, Instant closedAt) {
        return new EventReport(id, eventId, audienceAccountId, reason, content, receivedAt, status, closedAt);
    }

    /**
     * 결과를 정해 닫는다.
     *
     * @throws RuleViolationException 이미 닫은 신고면({@link EventErrorCode#EVENT_REPORT_ALREADY_CLOSED})
     */
    public void close(EventReportStatus result, Instant now) {
        if (!result.isClosed()) {
            throw new IllegalArgumentException("닫는 결과가 아닙니다: " + result);
        }
        if (status.isClosed()) {
            throw new RuleViolationException(EventErrorCode.EVENT_REPORT_ALREADY_CLOSED, "신고 " + id);
        }
        status = result;
        closedAt = Objects.requireNonNull(now, "now");
    }

    /** 저장 전이면 비어 있다. */
    public OptionalLong id() {
        return id == null ? OptionalLong.empty() : OptionalLong.of(id);
    }

    public long eventId() {
        return eventId;
    }

    public long audienceAccountId() {
        return audienceAccountId;
    }

    public EventReportReason reason() {
        return reason;
    }

    public Optional<String> content() {
        return Optional.ofNullable(content);
    }

    public Instant receivedAt() {
        return receivedAt;
    }

    public EventReportStatus status() {
        return status;
    }

    public Optional<Instant> closedAt() {
        return Optional.ofNullable(closedAt);
    }
}
