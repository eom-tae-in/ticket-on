package com.ticketon.application.admin.query;

import com.ticketon.domain.organizer.BusinessStatus;
import com.ticketon.domain.organizer.OrganizerStatus;
import com.ticketon.domain.organizer.SuspensionStage;

/**
 * 관리자 주최자 목록의 한 줄.
 *
 * @param ownerEmail        지금 소유자의 이메일. 닫혔거나 영구 정지돼 소유자가 없으면 null
 * @param businessStatus    사업자인지
 * @param suspensionStage   걸려 있는 정지 단계. 없으면 null
 * @param ongoingEvents     판매를 시작했고 끝나지 않은 행사 수
 * @param cancelledSessions 회차 취소와 공연 중단 횟수
 * @param cancelledEvents   행사 취소 횟수
 * @param receivable        받지 못한 미수금(원)
 */
public record ListedOrganizer(long organizerId, String name, String ownerEmail, BusinessStatus businessStatus, OrganizerStatus status,
        SuspensionStage suspensionStage, int ongoingEvents, int cancelledSessions, int cancelledEvents, long receivable) {
}
