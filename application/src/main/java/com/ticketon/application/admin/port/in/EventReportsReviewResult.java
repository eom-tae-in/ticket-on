package com.ticketon.application.admin.port.in;

import com.ticketon.application.event.query.EventChangeHistoryEntry;
import com.ticketon.domain.event.EventReportReason;
import com.ticketon.domain.event.EventStatus;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * 신고 처리 화면.
 *
 * @param publicAddress    행사 화면을 여는 공개 주소
 * @param ownerEmail       주최자에게 확인할 때 쓰는 소유자 이메일
 * @param correctable      주최자가 고칠 수 있는 행사인지. 아니면 수정 요청 대신 페이지를 내린다
 * @param pageTakenDown    페이지가 이미 내려가 있는지
 * @param reports          기다리는 신고 — 받은 순서
 * @param sessions         회차 — 날짜 순. 지연과 출연자 변경을 대신 처리할 때 고른다
 * @param changes          변경 이력 — 바뀐 순서. 판매를 시작할 때의 첫 버전은 뺀다
 * @param performerNotices 주최자가 알린 출연자 변경 — 알린 순서
 */
public record EventReportsReviewResult(long eventId, String eventTitle, String publicAddress, long organizerId, String organizerName,
        String ownerEmail, EventStatus eventStatus, boolean correctable, boolean pageTakenDown, List<Report> reports, List<Session> sessions,
        List<EventChangeHistoryEntry> changes, List<PerformerNotice> performerNotices) {

    /**
     * @param content       직접 적은 내용. 없으면 null
     * @param reporterEmail 신고한 관객의 이메일 — 되풀이되는 허위 신고를 가린다. 탈퇴했으면 null
     */
    public record Report(EventReportReason reason, String content, Instant receivedAt, String reporterEmail) {
    }

    /** @param startTime 종일형이면 null */
    public record Session(long sessionId, LocalDate date, LocalTime startTime, boolean started, boolean cancelled) {
    }

    /** @param startTime 종일형이면 null */
    public record PerformerNotice(LocalDate sessionDate, LocalTime startTime, String description, Instant announcedAt) {
    }
}
