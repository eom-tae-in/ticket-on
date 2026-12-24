package com.ticketon.api.admin;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.api.event.EventStatusCode;
import com.ticketon.api.event.EventVisibilityCode;
import com.ticketon.application.admin.port.in.BrowseDirectoryUseCase;
import com.ticketon.application.admin.query.EventDirectoryFilter;
import com.ticketon.application.admin.query.EventDirectoryPage;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** 관리자 행사 목록 한 쪽({@link EventDirectoryPage}). */
@Schema(description = "관리자 행사 목록 한 쪽 — 작성 중과 비공개까지 모두")
public record AdminEventListResponse(
        @ArraySchema(arraySchema = @Schema(description = "행사 — 최근에 만든 것부터", requiredMode = REQUIRED))
        List<AdminEventListItem> events,

        @Schema(description = "조건에 맞는 행사 수", requiredMode = REQUIRED)
        int total,

        @Schema(description = "한 쪽에 보이는 수", example = "50", requiredMode = REQUIRED)
        int pageSize,

        @Schema(description = "묶음마다의 행사 수. 검색어와 상관없다", requiredMode = REQUIRED)
        AdminEventListCounts counts) {

    static AdminEventListResponse from(EventDirectoryPage page) {
        Map<EventDirectoryFilter, Integer> counts = page.counts();
        return new AdminEventListResponse(page.events().stream().map(event -> new AdminEventListItem(event.eventId(), event.publicAddress(),
                event.title(), event.organizerId(), event.organizerName(), EventStatusCode.from(event.status()),
                EventVisibilityCode.from(event.visibility()), event.genreName(), event.takenDown(), event.firstDate(), event.lastDate())).toList(),
                page.total(), BrowseDirectoryUseCase.PAGE_SIZE, new AdminEventListCounts(counts.get(EventDirectoryFilter.ALL),
                        counts.get(EventDirectoryFilter.ON_SALE), counts.get(EventDirectoryFilter.SALES_PAUSED),
                        counts.get(EventDirectoryFilter.TAKEN_DOWN), counts.get(EventDirectoryFilter.OTHER_CATEGORY)));
    }

    /** 행사 한 줄. */
    @Schema(description = "관리자가 보는 행사 한 줄")
    public record AdminEventListItem(
            @Schema(description = "행사 id", requiredMode = REQUIRED)
            long eventId,

            @Schema(description = "공개 주소", requiredMode = REQUIRED)
            String publicAddress,

            @Schema(description = "행사 이름", example = "겨울 별빛 콘서트", requiredMode = REQUIRED)
            String title,

            @Schema(description = "주최자 id", requiredMode = REQUIRED)
            long organizerId,

            @Schema(description = "주최자명", example = "별빛기획", requiredMode = REQUIRED)
            String organizerName,

            @Schema(description = "상태", requiredMode = REQUIRED)
            EventStatusCode status,

            @Schema(description = "공개 범위", requiredMode = REQUIRED)
            EventVisibilityCode visibility,

            @Schema(description = "기타를 고르고 적은 장르. 정식 카테고리면 null", nullable = true)
            String genreName,

            @Schema(description = "관리자가 페이지를 내렸는지", requiredMode = REQUIRED)
            boolean takenDown,

            @Schema(description = "첫 날짜. 정하지 않았으면 null", nullable = true)
            LocalDate firstDate,

            @Schema(description = "마지막 날짜. 정하지 않았으면 null", nullable = true)
            LocalDate lastDate) {
    }

    /** 묶음마다의 수. */
    @Schema(description = "묶음마다의 행사 수")
    public record AdminEventListCounts(
            @Schema(description = "전체", requiredMode = REQUIRED) int all,
            @Schema(description = "판매 중", requiredMode = REQUIRED) int onSale,
            @Schema(description = "판매 중단", requiredMode = REQUIRED) int salesPaused,
            @Schema(description = "내린 페이지", requiredMode = REQUIRED) int takenDown,
            @Schema(description = "기타 카테고리", requiredMode = REQUIRED) int otherCategory) {
    }
}
