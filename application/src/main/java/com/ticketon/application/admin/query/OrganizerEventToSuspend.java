package com.ticketon.application.admin.query;

import com.ticketon.domain.event.EventStatus;

/**
 * 정지할 때 고르는 행사 하나.
 *
 * @param salesHeld 정지로 판매를 멈춰 두었는지
 */
public record OrganizerEventToSuspend(long eventId, String title, EventStatus status, boolean salesHeld) {
}
