package com.ticketon.application.admin.query;

import com.ticketon.domain.event.EventStatus;
import com.ticketon.domain.organizer.OrganizerLogo;
import com.ticketon.domain.organizer.OrganizerType;
import com.ticketon.domain.organizer.OwnershipChangeMethod;
import com.ticketon.domain.organizer.StaffRole;
import com.ticketon.domain.ticket.TicketCancellationReason;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * 관리자 주최자 상세 — 한 주최자에 남은 이력(docs/11 "구조", docs/13 "주최자 목록"). 정지 이력은 정지 화면이 따로 읽는다.
 *
 * @param summary          목록의 한 줄과 같은 것
 * @param type             승인된 신청서의 개인 · 단체
 * @param approvedAt       처음 승인된 때
 * @param closedAt         스스로 닫은 때. 닫지 않았으면 null
 * @param logo             로고. 없으면 null
 * @param reports          이 주최자의 행사가 받은 신고 수
 * @param staff            지금 운영진이 먼저, 그 다음 지난 운영진
 * @param events           최근에 만든 것부터
 * @param cancellations    최근 것부터
 * @param ownershipChanges 최근 것부터
 * @param nameChanges      최근 것부터
 * @param receivables      최근 것부터
 * @param operations       운영진의 최근 조작
 */
public record OrganizerDossier(ListedOrganizer summary, OrganizerType type, Instant approvedAt, Instant closedAt, String introduction,
        OrganizerLogo logo, int reports, List<Member> staff, List<HeldEvent> events, List<Cancellation> cancellations,
        List<OwnerChange> ownershipChanges, List<NameChange> nameChanges, List<Receivable> receivables, List<Operation> operations) {

    /** 소속 한 줄. email은 탈퇴했으면 null이고 endedAt은 지금 소속이면 null이다. */
    public record Member(long staffAccountId, String nickname, String email, StaffRole role, Instant startedAt, Instant endedAt) {
    }

    /** 행사 한 줄. 날짜를 정하지 않은 작성 중 행사는 날짜가 null이다. */
    public record HeldEvent(long eventId, String title, EventStatus status, LocalDate firstDate, LocalDate lastDate) {
    }

    /** 취소 한 건. byAdmin이면 정지로 관리자가 취소한 것이다. */
    public record Cancellation(long eventId, String eventTitle, TicketCancellationReason reason, boolean forceMajeure, boolean byAdmin,
            int sessions, Instant occurredAt) {
    }

    /** 소유자 변경 한 건. */
    public record OwnerChange(String previousOwner, String newOwner, OwnershipChangeMethod method, Instant changedAt) {
    }

    /** 주최자명 변경 한 건. */
    public record NameChange(String previousName, String newName, Instant changedAt) {
    }

    /** 미수금 한 건. open이면 아직 받지 못했다. */
    public record Receivable(long receivableId, String eventTitle, long amount, boolean open, Instant arisenAt) {
    }

    /** 운영진 조작 한 건. */
    public record Operation(String nickname, String summary, Instant operatedAt) {
    }
}
