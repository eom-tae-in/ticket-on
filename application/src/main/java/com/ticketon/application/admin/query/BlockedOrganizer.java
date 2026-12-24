package com.ticketon.application.admin.query;

import java.time.Instant;

/**
 * 차단 목록의 영구 정지한 주최자.
 *
 * @param contactPhone 마지막으로 승인된 신청서의 담당자 연락처
 * @param contactEmail 그 신청서의 이메일
 */
public record BlockedOrganizer(long organizerId, String name, String reason, String contactPhone, String contactEmail, Instant suspendedAt) {
}
