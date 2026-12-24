package com.ticketon.application.booking.port.in;

import com.ticketon.domain.account.AccountRef;

/**
 * @param ticketId  묶음권 티켓
 * @param sessionId 포기할 날의 회차
 */
public record ForfeitBundleDayCommand(AccountRef account, long ticketId, long sessionId) {
}
