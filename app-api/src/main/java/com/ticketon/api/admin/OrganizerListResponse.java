package com.ticketon.api.admin;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.api.organizer.BusinessStatusCode;
import com.ticketon.api.organizer.OrganizerStatusCode;
import com.ticketon.application.admin.port.in.BrowseDirectoryUseCase;
import com.ticketon.application.admin.query.ListedOrganizer;
import com.ticketon.application.admin.query.OrganizerDirectoryFilter;
import com.ticketon.application.admin.query.OrganizerDirectoryPage;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import java.util.Map;

/** 관리자 주최자 목록 한 쪽({@link OrganizerDirectoryPage}). */
@Schema(description = "관리자 주최자 목록 한 쪽")
public record OrganizerListResponse(
        @ArraySchema(arraySchema = @Schema(description = "주최자 — 최근에 만들어진 것부터", requiredMode = REQUIRED))
        List<OrganizerListItem> organizers,

        @Schema(description = "조건에 맞는 주최자 수", requiredMode = REQUIRED)
        int total,

        @Schema(description = "한 쪽에 보이는 수", example = "50", requiredMode = REQUIRED)
        int pageSize,

        @Schema(description = "묶음마다의 주최자 수. 검색어와 상관없다", requiredMode = REQUIRED)
        OrganizerListCounts counts) {

    static OrganizerListResponse from(OrganizerDirectoryPage page) {
        Map<OrganizerDirectoryFilter, Integer> counts = page.counts();
        return new OrganizerListResponse(page.organizers().stream().map(OrganizerListItem::from).toList(), page.total(),
                BrowseDirectoryUseCase.PAGE_SIZE, new OrganizerListCounts(counts.get(OrganizerDirectoryFilter.ALL),
                        counts.get(OrganizerDirectoryFilter.ACTIVE), counts.get(OrganizerDirectoryFilter.SUSPENDED),
                        counts.get(OrganizerDirectoryFilter.CLOSED), counts.get(OrganizerDirectoryFilter.WITH_RECEIVABLE)));
    }

    /** 주최자 한 줄. */
    @Schema(description = "관리자가 보는 주최자 한 줄")
    public record OrganizerListItem(
            @Schema(description = "주최자 id", requiredMode = REQUIRED)
            long organizerId,

            @Schema(description = "주최자명", example = "별빛기획", requiredMode = REQUIRED)
            String name,

            @Schema(description = "지금 소유자의 이메일. 닫혔거나 영구 정지돼 소유자가 없으면 null", nullable = true)
            String ownerEmail,

            @Schema(description = "사업자인지", requiredMode = REQUIRED)
            BusinessStatusCode businessStatus,

            @Schema(description = "상태", requiredMode = REQUIRED)
            OrganizerStatusCode status,

            @Schema(description = "걸려 있는 정지 단계. 없으면 null", nullable = true)
            SuspensionStageCode suspensionStage,

            @Schema(description = "진행 중인 행사 수", example = "2", requiredMode = REQUIRED)
            int ongoingEvents,

            @Schema(description = "회차 취소와 공연 중단 횟수", example = "1", requiredMode = REQUIRED)
            int cancelledSessions,

            @Schema(description = "행사 취소 횟수", example = "0", requiredMode = REQUIRED)
            int cancelledEvents,

            @Schema(description = "받지 못한 미수금(원)", example = "0", requiredMode = REQUIRED)
            long receivable) {

        static OrganizerListItem from(ListedOrganizer organizer) {
            return new OrganizerListItem(organizer.organizerId(), organizer.name(), organizer.ownerEmail(),
                    BusinessStatusCode.from(organizer.businessStatus()), OrganizerStatusCode.from(organizer.status()),
                    organizer.suspensionStage() == null ? null : SuspensionStageCode.from(organizer.suspensionStage()), organizer.ongoingEvents(),
                    organizer.cancelledSessions(), organizer.cancelledEvents(), organizer.receivable());
        }
    }

    /** 묶음마다의 수. */
    @Schema(description = "묶음마다의 주최자 수")
    public record OrganizerListCounts(
            @Schema(description = "전체", requiredMode = REQUIRED) int all,
            @Schema(description = "활동 중", requiredMode = REQUIRED) int active,
            @Schema(description = "정지", requiredMode = REQUIRED) int suspended,
            @Schema(description = "닫힘", requiredMode = REQUIRED) int closed,
            @Schema(description = "미수금 있음", requiredMode = REQUIRED) int withReceivable) {
    }
}
