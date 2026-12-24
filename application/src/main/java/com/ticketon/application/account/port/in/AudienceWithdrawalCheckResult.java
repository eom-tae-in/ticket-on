package com.ticketon.application.account.port.in;

/** @param upcomingTicketCount 공연 전 티켓 수. 0이어야 탈퇴할 수 있다 */
public record AudienceWithdrawalCheckResult(int upcomingTicketCount) {
}
