package com.ticketon.api.admin;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.api.admin.OrganizerListResponse.OrganizerListItem;
import com.ticketon.api.event.EventStatusCode;
import com.ticketon.api.organizer.OrganizerTypeCode;
import com.ticketon.api.organizer.StaffRoleCode;
import com.ticketon.application.admin.port.in.OrganizerDossierResult;
import com.ticketon.application.admin.query.OrganizerDossier;
import com.ticketon.common.KoreanTime;
import com.ticketon.domain.organizer.OwnershipChangeMethod;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

/** 관리자 주최자 상세({@link OrganizerDossierResult}). 정지 이력은 정지 화면 API가 준다. */
@Schema(description = "관리자 주최자 상세 — 한 주최자에 남은 이력. 정지 이력은 정지 화면 API에 있다")
public record OrganizerDossierResponse(
        @Schema(description = "목록의 한 줄과 같은 것", requiredMode = REQUIRED)
        OrganizerListItem summary,

        @Schema(description = "개인인지 단체인지. 승인된 신청서가 없으면 null", nullable = true)
        OrganizerTypeCode type,

        @Schema(description = "처음 승인된 날. 승인된 신청서가 없으면 null", nullable = true)
        LocalDate approvedOn,

        @Schema(description = "스스로 닫은 날. 닫지 않았으면 null", nullable = true)
        LocalDate closedOn,

        @Schema(description = "소개. 없으면 null", nullable = true)
        String introduction,

        @Schema(description = "로고 주소. 없으면 null", nullable = true)
        String logoUrl,

        @Schema(description = "이 주최자의 행사가 받은 신고 수", example = "9", requiredMode = REQUIRED)
        int reports,

        @ArraySchema(arraySchema = @Schema(description = "운영진 — 지금 운영진부터", requiredMode = REQUIRED))
        List<DossierStaff> staff,

        @ArraySchema(arraySchema = @Schema(description = "행사 — 최근 것부터", requiredMode = REQUIRED))
        List<DossierEvent> events,

        @ArraySchema(arraySchema = @Schema(description = "회차 · 행사 취소 — 최근 것부터", requiredMode = REQUIRED))
        List<DossierCancellation> cancellations,

        @ArraySchema(arraySchema = @Schema(description = "소유자 변경 — 최근 것부터", requiredMode = REQUIRED))
        List<DossierOwnerChange> ownershipChanges,

        @ArraySchema(arraySchema = @Schema(description = "주최자명 변경 — 최근 것부터", requiredMode = REQUIRED))
        List<DossierNameChange> nameChanges,

        @ArraySchema(arraySchema = @Schema(description = "미수금 — 최근 것부터", requiredMode = REQUIRED))
        List<DossierReceivable> receivables,

        @ArraySchema(arraySchema = @Schema(description = "운영진의 최근 조작 — 50개까지", requiredMode = REQUIRED))
        List<DossierOperation> operations) {

    static OrganizerDossierResponse from(OrganizerDossierResult result) {
        OrganizerDossier dossier = result.dossier();
        return new OrganizerDossierResponse(OrganizerListItem.from(dossier.summary()),
                dossier.type() == null ? null : OrganizerTypeCode.from(dossier.type()), dateOf(dossier.approvedAt()), dateOf(dossier.closedAt()),
                dossier.introduction(), result.logoUrl(), dossier.reports(),
                dossier.staff().stream().map(member -> new DossierStaff(member.staffAccountId(), member.nickname(), member.email(),
                        StaffRoleCode.from(member.role()), dateOf(member.startedAt()), dateOf(member.endedAt()))).toList(),
                dossier.events().stream().map(event -> new DossierEvent(event.eventId(), event.title(), EventStatusCode.from(event.status()),
                        event.firstDate(), event.lastDate())).toList(),
                dossier.cancellations().stream().map(cancellation -> new DossierCancellation(cancellation.eventId(), cancellation.eventTitle(),
                        cancellation.reason().label(), cancellation.forceMajeure(), cancellation.byAdmin(), cancellation.sessions(),
                        korean(cancellation.occurredAt()))).toList(),
                dossier.ownershipChanges().stream().map(change -> new DossierOwnerChange(change.previousOwner(), change.newOwner(),
                        change.method() == OwnershipChangeMethod.CLAIM_APPROVAL, korean(change.changedAt()))).toList(),
                dossier.nameChanges().stream().map(change -> new DossierNameChange(change.previousName(), change.newName(),
                        korean(change.changedAt()))).toList(),
                dossier.receivables().stream().map(receivable -> new DossierReceivable(receivable.receivableId(), receivable.eventTitle(),
                        receivable.amount(), receivable.open(), dateOf(receivable.arisenAt()))).toList(),
                dossier.operations().stream().map(operation -> new DossierOperation(operation.nickname(), operation.summary(),
                        korean(operation.operatedAt()))).toList());
    }

    private static OffsetDateTime korean(Instant instant) {
        return instant.atZone(KoreanTime.ZONE).toOffsetDateTime();
    }

    private static LocalDate dateOf(Instant instant) {
        return instant == null ? null : KoreanTime.toDate(instant);
    }

    /** 운영진 한 사람의 소속. */
    @Schema(description = "주최자 상세의 운영진")
    public record DossierStaff(
            @Schema(description = "운영진 계정 id", requiredMode = REQUIRED) long staffAccountId,
            @Schema(description = "닉네임", requiredMode = REQUIRED) String nickname,
            @Schema(description = "이메일. 탈퇴했으면 null", nullable = true) String email,
            @Schema(description = "역할", requiredMode = REQUIRED) StaffRoleCode role,
            @Schema(description = "시작한 날", requiredMode = REQUIRED) LocalDate startedOn,
            @Schema(description = "끝난 날. 지금 운영진이면 null", nullable = true) LocalDate endedOn) {
    }

    /** 행사. */
    @Schema(description = "주최자 상세의 행사")
    public record DossierEvent(
            @Schema(description = "행사 id", requiredMode = REQUIRED) long eventId,
            @Schema(description = "행사 이름", requiredMode = REQUIRED) String title,
            @Schema(description = "상태", requiredMode = REQUIRED) EventStatusCode status,
            @Schema(description = "첫 날짜. 정하지 않았으면 null", nullable = true) LocalDate firstDate,
            @Schema(description = "마지막 날짜. 정하지 않았으면 null", nullable = true) LocalDate lastDate) {
    }

    /** 취소 한 건. */
    @Schema(description = "주최자 상세의 취소 한 건")
    public record DossierCancellation(
            @Schema(description = "행사 id", requiredMode = REQUIRED) long eventId,
            @Schema(description = "행사 이름", requiredMode = REQUIRED) String eventTitle,
            @Schema(description = "무엇을 취소했는지", example = "회차 취소", requiredMode = REQUIRED) String reason,
            @Schema(description = "불가항력으로 신청했는지", requiredMode = REQUIRED) boolean forceMajeure,
            @Schema(description = "정지로 관리자가 취소했는지", requiredMode = REQUIRED) boolean byAdmin,
            @Schema(description = "취소한 회차 수", requiredMode = REQUIRED) int sessions,
            @Schema(description = "취소한 시각", requiredMode = REQUIRED) OffsetDateTime occurredAt) {
    }

    /** 소유자 변경 한 건. */
    @Schema(description = "주최자 상세의 소유자 변경 한 건")
    public record DossierOwnerChange(
            @Schema(description = "앞 소유자의 닉네임", requiredMode = REQUIRED) String previousOwner,
            @Schema(description = "새 소유자의 닉네임", requiredMode = REQUIRED) String newOwner,
            @Schema(description = "소유자 이전 신청을 관리자가 승인해 바뀌었는지", requiredMode = REQUIRED) boolean byClaim,
            @Schema(description = "바뀐 시각", requiredMode = REQUIRED) OffsetDateTime changedAt) {
    }

    /** 주최자명 변경 한 건. */
    @Schema(description = "주최자 상세의 주최자명 변경 한 건")
    public record DossierNameChange(
            @Schema(description = "앞 이름", requiredMode = REQUIRED) String previousName,
            @Schema(description = "새 이름", requiredMode = REQUIRED) String newName,
            @Schema(description = "바뀐 시각", requiredMode = REQUIRED) OffsetDateTime changedAt) {
    }

    /** 미수금 한 건. */
    @Schema(description = "주최자 상세의 미수금 한 건")
    public record DossierReceivable(
            @Schema(description = "미수금 id", requiredMode = REQUIRED) long receivableId,
            @Schema(description = "생긴 행사", requiredMode = REQUIRED) String eventTitle,
            @Schema(description = "금액(원)", requiredMode = REQUIRED) long amount,
            @Schema(description = "아직 받지 못했는지", requiredMode = REQUIRED) boolean open,
            @Schema(description = "생긴 날", requiredMode = REQUIRED) LocalDate arisenOn) {
    }

    /** 운영진 조작 한 건. */
    @Schema(description = "주최자 상세의 운영진 조작 한 건")
    public record DossierOperation(
            @Schema(description = "조작한 운영진의 닉네임", requiredMode = REQUIRED) String nickname,
            @Schema(description = "한 일", requiredMode = REQUIRED) String summary,
            @Schema(description = "시각", requiredMode = REQUIRED) OffsetDateTime operatedAt) {
    }
}
