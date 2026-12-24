package com.ticketon.application.invitation.port.in;

/**
 * 발권한 초대권.
 *
 * @param invitationId 초대권 id
 * @param recipient    받는 사람 / 용도
 * @param ticketCount  장수
 * @param link         받는 사람에게 보낼 링크 페이지 주소
 */
public record IssuedInvitationResult(long invitationId, String recipient, int ticketCount, String link) {
}
