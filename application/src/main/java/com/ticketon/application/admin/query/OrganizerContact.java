package com.ticketon.application.admin.query;

import com.ticketon.domain.organizer.OrganizerType;

/**
 * 신청을 심사하며 확인한 주최자의 이름과 연락처 — 마지막으로 승인된 신청서의 것이다.
 *
 * @param name 개인이면 이름, 단체면 단체명
 */
public record OrganizerContact(OrganizerType type, String name, String phoneNumber) {
}
