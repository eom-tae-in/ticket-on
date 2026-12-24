package com.ticketon.application.organizer.port.in;

import com.ticketon.domain.organizer.StaffRole;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * 한 주최자의 지금 운영진 목록 — 소유자가 먼저(docs/13 "운영진 관리 — 운영진 목록 (소유자 · 운영자)").
 *
 * @param members     지금 운영진. 나간 사람은 빠진다.
 * @param invitations 답을 기다리는 초대. 소유자가 볼 때만 담기고, 운영자가 보면 비어 있다.
 */
public record StaffListResult(List<Member> members, List<Invitation> invitations) {

    public StaffListResult {
        members = List.copyOf(members);
        invitations = List.copyOf(invitations);
    }

    /**
     * 운영진 한 사람 — 실명 대신 닉네임으로 보인다.
     *
     * @param staffAccountId 운영진 계정 id — 내보낼 사람을 가리킬 때 쓴다
     * @param nickname       닉네임
     * @param email          운영진 로그인 이메일. 소유자가 볼 때만 있다.
     * @param role           그 주최자에서의 역할
     * @param since          지금 역할로 소속된 일시
     */
    public record Member(long staffAccountId, String nickname, Optional<String> email, StaffRole role, Instant since) {

        public Member {
            Objects.requireNonNull(nickname, "nickname");
            Objects.requireNonNull(email, "email");
            Objects.requireNonNull(role, "role");
            Objects.requireNonNull(since, "since");
        }
    }

    /**
     * 답을 기다리는 운영자 초대 한 건.
     *
     * @param invitationId 초대 id — 취소할 초대를 가리킬 때 쓴다
     * @param inviteeEmail 초대받은 이메일
     * @param invitedAt    보낸 일시
     * @param expiresAt    유효 기간이 끝나는 일시
     */
    public record Invitation(long invitationId, String inviteeEmail, Instant invitedAt, Instant expiresAt) {

        public Invitation {
            Objects.requireNonNull(inviteeEmail, "inviteeEmail");
            Objects.requireNonNull(invitedAt, "invitedAt");
            Objects.requireNonNull(expiresAt, "expiresAt");
        }
    }
}
