package com.ticketon.domain.organizer;

import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.policy.QuantityPolicy;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;

/**
 * 주최자에 건 정지 한 번(docs/01 "정지 4단계"). 한 주최자에 걸려 있는 정지는 하나이고, 단계를 올리면 앞의 정지가 끝나고 새 정지가 된다. 고른 행사의
 * 판매 중단과 취소는 여기 남기지 않는다 — 행사의 판매 중단 이력과 취소 이력이 갖는다.
 */
public final class OrganizerSuspension {

    private final Long id;
    private final long organizerId;
    private final SuspensionStage stage;
    private final String reason;
    private final Instant suspendedAt;
    private Instant endedAt;

    private OrganizerSuspension(Long id, long organizerId, SuspensionStage stage, String reason, Instant suspendedAt, Instant endedAt) {
        this.id = id;
        this.organizerId = organizerId;
        this.stage = Objects.requireNonNull(stage, "stage");
        this.reason = reason.strip();
        this.suspendedAt = Objects.requireNonNull(suspendedAt, "suspendedAt");
        this.endedAt = endedAt;
        if (this.reason.isEmpty() || this.reason.length() > QuantityPolicy.ADMIN_ACTION_REASON_MAXIMUM_LENGTH) {
            throw new IllegalArgumentException("정지 사유의 길이가 맞지 않습니다: " + this.reason.length());
        }
    }

    /**
     * 정지한다. 걸려 있던 정지는 여기서 끝난다. 같은 단계를 다시 걸 수 있다 — 대상 행사를 더 고를 때 쓴다.
     *
     * @param current 지금 걸려 있는 정지
     * @param reason  주최자에게 알리는 사유
     * @throws RuleViolationException 지금보다 낮은 단계면({@link OrganizerErrorCode#SUSPENSION_STAGE_LOWER}) — 먼저 해제한다
     */
    public static OrganizerSuspension suspend(long organizerId, SuspensionStage stage, String reason, Optional<OrganizerSuspension> current,
            Instant now) {
        current.ifPresent(active -> {
            if (active.stage.compareTo(stage) > 0) {
                throw new RuleViolationException(OrganizerErrorCode.SUSPENSION_STAGE_LOWER,
                        "주최자 " + organizerId + ", 지금 " + active.stage + ", 요청 " + stage);
            }
            active.end(now);
        });
        return new OrganizerSuspension(null, organizerId, stage, reason, now, null);
    }

    /** 저장소에서 읽은 값으로 되살린다. */
    public static OrganizerSuspension restore(long id, long organizerId, SuspensionStage stage, String reason, Instant suspendedAt,
            Instant endedAt) {
        return new OrganizerSuspension(id, organizerId, stage, reason, suspendedAt, endedAt);
    }

    /**
     * 해제한다. 이미 나간 환불과 취소는 되돌리지 않는다.
     *
     * @throws RuleViolationException 영구 정지면({@link OrganizerErrorCode#PERMANENT_SUSPENSION_NOT_LIFTABLE})
     */
    public void lift(Instant now) {
        if (stage == SuspensionStage.PERMANENT) {
            throw new RuleViolationException(OrganizerErrorCode.PERMANENT_SUSPENSION_NOT_LIFTABLE, "주최자 " + organizerId);
        }
        end(now);
    }

    private void end(Instant now) {
        if (endedAt != null) {
            throw new IllegalStateException("이미 끝난 정지입니다: 주최자 " + organizerId);
        }
        endedAt = Objects.requireNonNull(now, "now");
    }

    /** 저장 전이면 비어 있다. */
    public OptionalLong id() {
        return id == null ? OptionalLong.empty() : OptionalLong.of(id);
    }

    public long organizerId() {
        return organizerId;
    }

    public SuspensionStage stage() {
        return stage;
    }

    public String reason() {
        return reason;
    }

    public Instant suspendedAt() {
        return suspendedAt;
    }

    /** 해제했거나 단계를 바꾼 시각. 걸려 있으면 비어 있다. */
    public Optional<Instant> endedAt() {
        return Optional.ofNullable(endedAt);
    }
}
