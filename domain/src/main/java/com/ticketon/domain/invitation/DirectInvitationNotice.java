package com.ticketon.domain.invitation;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/**
 * 직접 알려야 할 초대권 — 링크만 복사해 보낸 초대권에 알릴 일(회차 취소 · 연기 · 시간 변경 등)이 생겼다. 우리가 연락할 수단이 없어 주최자 화면에 띄우고,
 * 주최자가 알렸다고 할 때까지 남긴다(docs/09 "회차가 취소되거나 바뀌면").
 */
public final class DirectInvitationNotice {

    public static final int MAX_SUMMARY_LENGTH = 200;

    private final Long id;
    private final long invitationId;
    private final String summary;
    private final Instant createdAt;
    private Instant confirmedAt;

    private DirectInvitationNotice(Long id, long invitationId, String summary, Instant createdAt, Instant confirmedAt) {
        if (summary.isBlank() || summary.length() > MAX_SUMMARY_LENGTH) {
            throw new IllegalArgumentException("알릴 일은 1~" + MAX_SUMMARY_LENGTH + "자입니다: " + summary.length());
        }
        this.id = id;
        this.invitationId = invitationId;
        this.summary = summary;
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
        this.confirmedAt = confirmedAt;
    }

    /** @param summary 알릴 일 한 줄 — "3월 14일(일) 19:00 회차 취소" */
    public static DirectInvitationNotice of(long invitationId, String summary, Instant now) {
        return new DirectInvitationNotice(null, invitationId, summary, now, null);
    }

    public static DirectInvitationNotice restore(long id, long invitationId, String summary, Instant createdAt, Instant confirmedAt) {
        return new DirectInvitationNotice(id, invitationId, summary, createdAt, confirmedAt);
    }

    /** 주최자가 직접 알렸다. 이미 알렸으면 처음 알린 때를 그대로 둔다. */
    public void confirm(Instant now) {
        if (confirmedAt == null) {
            confirmedAt = now;
        }
    }

    public Optional<Long> id() {
        return Optional.ofNullable(id);
    }

    public long invitationId() {
        return invitationId;
    }

    public String summary() {
        return summary;
    }

    public Instant createdAt() {
        return createdAt;
    }

    /** 아직 알리지 않았으면 비어 있다. */
    public Optional<Instant> confirmedAt() {
        return Optional.ofNullable(confirmedAt);
    }
}
