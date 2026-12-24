package com.ticketon.domain.organizer;

import com.ticketon.domain.account.EmailAddress;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;

/**
 * 영구 정지한 주최자의 소유자나 가담한 운영자를 사람으로 차단한 것(docs/01 "정지 4단계"). 새 주최자 신청과 운영자 초대 수락을 이메일이 같으면 막는다.
 * 이름과 이메일은 차단한 때의 것이다 — 그 사람이 탈퇴해도 심사할 때 대조한다.
 */
public final class StaffBlock {

    private final Long id;
    private final long staffAccountId;
    private final long organizerId;
    private final StaffRole role;
    private final String name;
    private final EmailAddress email;
    private final Instant blockedAt;
    private Instant liftedAt;

    private StaffBlock(Long id, long staffAccountId, long organizerId, StaffRole role, String name, EmailAddress email, Instant blockedAt,
            Instant liftedAt) {
        this.id = id;
        this.staffAccountId = staffAccountId;
        this.organizerId = organizerId;
        this.role = Objects.requireNonNull(role, "role");
        this.name = Objects.requireNonNull(name, "name");
        this.email = Objects.requireNonNull(email, "email");
        this.blockedAt = Objects.requireNonNull(blockedAt, "blockedAt");
        this.liftedAt = liftedAt;
    }

    /** @param membership 영구 정지한 주최자에서의 소속 */
    public static StaffBlock block(StaffMembership membership, String name, EmailAddress email, Instant now) {
        return new StaffBlock(null, membership.staffAccountId(), membership.organizerId(), membership.role(), name, email, now, null);
    }

    /** 저장소에서 읽은 값으로 되살린다. */
    public static StaffBlock restore(long id, long staffAccountId, long organizerId, StaffRole role, String name, EmailAddress email,
            Instant blockedAt, Instant liftedAt) {
        return new StaffBlock(id, staffAccountId, organizerId, role, name, email, blockedAt, liftedAt);
    }

    /** 잘못 차단한 사람을 푼다. */
    public void lift(Instant now) {
        if (liftedAt != null) {
            throw new IllegalStateException("이미 푼 차단입니다: " + id);
        }
        liftedAt = Objects.requireNonNull(now, "now");
    }

    /** 저장 전이면 비어 있다. */
    public OptionalLong id() {
        return id == null ? OptionalLong.empty() : OptionalLong.of(id);
    }

    public long staffAccountId() {
        return staffAccountId;
    }

    public long organizerId() {
        return organizerId;
    }

    public StaffRole role() {
        return role;
    }

    public String name() {
        return name;
    }

    public EmailAddress email() {
        return email;
    }

    public Instant blockedAt() {
        return blockedAt;
    }

    public Optional<Instant> liftedAt() {
        return Optional.ofNullable(liftedAt);
    }
}
