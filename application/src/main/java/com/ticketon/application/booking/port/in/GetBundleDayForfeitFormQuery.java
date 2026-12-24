package com.ticketon.application.booking.port.in;

import com.ticketon.domain.account.AccountRef;

/** @param ticketId 하루를 포기할 묶음권 */
public record GetBundleDayForfeitFormQuery(AccountRef account, long ticketId) {
}
