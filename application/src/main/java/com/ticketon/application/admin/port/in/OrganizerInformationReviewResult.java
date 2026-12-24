package com.ticketon.application.admin.port.in;

import com.ticketon.application.admin.query.OrganizerContact;
import com.ticketon.domain.organizer.OrganizerInformationRequest;

/**
 * 비사업자 주최자 정보 제공 요청의 처리 화면.
 *
 * @param organizerName 주최자의 지금 이름
 * @param audienceEmail 정보를 받을 관객. 탈퇴했으면 null
 * @param contact       제공할 정보
 */
public record OrganizerInformationReviewResult(OrganizerInformationRequest request, String organizerName, String eventTitle, String bookingNumber,
        String audienceEmail, OrganizerContact contact) {
}
