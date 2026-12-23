package com.ticketon.api.event;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.application.event.port.in.PublicEventListResult;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.util.List;

@Schema(description = "공개 행사 목록의 한 쪽")
public record PublicEventListResponse(
        @ArraySchema(arraySchema = @Schema(description = "카드", requiredMode = REQUIRED))
        List<PublicEventCard> events,

        @Schema(description = "조건에 맞는 행사 전체의 수", example = "24", requiredMode = REQUIRED)
        int totalCount,

        @Schema(description = "다음 쪽이 있는지", requiredMode = REQUIRED)
        boolean hasNext) {

    static PublicEventListResponse from(PublicEventListResult result) {
        return new PublicEventListResponse(result.events().stream().map(PublicEventCard::from).toList(), result.totalCount(), result.hasNext());
    }

    @Schema(description = "행사 카드")
    public record PublicEventCard(
            @Schema(description = "행사 페이지 주소에 쓰는 값", example = "Pq7rS2tU9vW4xY6zA1bC3dE5fG8hJ0kL", requiredMode = REQUIRED)
            String publicAddress,

            @Schema(description = "제목", example = "2026 봄 정기공연 〈열두 번째 달〉", requiredMode = REQUIRED)
            String title,

            @Schema(description = "유형", requiredMode = REQUIRED)
            EventTypeCode type,

            @Schema(description = "포스터의 공개 주소. 없으면 null", nullable = true)
            String posterUrl,

            @Schema(description = "첫 날짜 — 취소된 회차는 빼고", example = "2026-03-10", requiredMode = REQUIRED)
            LocalDate firstDate,

            @Schema(description = "마지막 날짜 — 취소된 회차는 빼고", example = "2026-03-22", requiredMode = REQUIRED)
            LocalDate lastDate,

            @Schema(description = "공연장 이름", example = "새벽 소극장", requiredMode = REQUIRED)
            String venueName,

            @Schema(description = "주최자명", example = "극단 열두달", requiredMode = REQUIRED)
            String organizerName,

            @Schema(description = "배지. 붙일 것이 없으면 null. 정확한 잔여는 싣지 않는다", nullable = true)
            PublicEventBadgeCode badge) {

        static PublicEventCard from(PublicEventListResult.PublicEvent event) {
            return new PublicEventCard(event.publicAddress(), event.title(), EventTypeCode.from(event.type()), event.posterUrl(),
                    event.firstDate(), event.lastDate(), event.venueName(), event.organizerName(),
                    event.badge() == null ? null : PublicEventBadgeCode.from(event.badge()));
        }
    }
}
