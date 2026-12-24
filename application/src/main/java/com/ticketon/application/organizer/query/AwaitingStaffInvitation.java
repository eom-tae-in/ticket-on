package com.ticketon.application.organizer.query;

import java.time.Instant;
import java.util.Objects;

/**
 * 답을 기다리는 운영자 초대 한 건 — 운영진 목록에서 소유자에게만 보인다. 유효 기간이 지났거나 취소한 초대는 빠진다.
 *
 * @param invitationId 초대 id — 취소할 초대를 가리킬 때 쓴다
 * @param inviteeEmail 초대받은 이메일
 * @param invitedAt    보낸 일시
 * @param expiresAt    유효 기간이 끝나는 일시
 */
public record AwaitingStaffInvitation(long invitationId, String inviteeEmail, Instant invitedAt, Instant expiresAt) {

    public AwaitingStaffInvitation {
        Objects.requireNonNull(inviteeEmail, "inviteeEmail");
        Objects.requireNonNull(invitedAt, "invitedAt");
        Objects.requireNonNull(expiresAt, "expiresAt");
    }
}
