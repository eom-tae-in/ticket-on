package com.ticketon.api.event;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.NOT_REQUIRED;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.api.account.InitialAvatarResponse;
import com.ticketon.api.organizer.StaffRoleCode;
import com.ticketon.application.event.port.in.OrganizerPageResult;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.util.List;

@Schema(description = "주최자 페이지")
public record OrganizerPageResponse(
        @Schema(description = "주최자 id", example = "12", requiredMode = REQUIRED)
        long organizerId,

        @Schema(description = "주최자명", example = "극단 열두달", requiredMode = REQUIRED)
        String name,

        @Schema(description = "소개. 없으면 null", example = "대학로에서 1년에 두세 번 정기공연을 올리는 극단입니다.", requiredMode = NOT_REQUIRED, nullable = true)
        String introduction,

        @Schema(description = "SNS 링크", requiredMode = REQUIRED)
        List<String> snsLinks,

        @Schema(description = "로고. 없으면 null이고 첫 글자 표시를 보인다", requiredMode = NOT_REQUIRED, nullable = true)
        String logoUrl,

        @Schema(description = "첫 글자 표시", requiredMode = REQUIRED)
        InitialAvatarResponse avatar,

        @Schema(description = "활동을 끝낸(닫힌) 주최자인지", requiredMode = REQUIRED)
        boolean closed,

        @Schema(description = "지금 운영진. 소유자가 먼저다", requiredMode = REQUIRED)
        List<OrganizerPageStaffResponse> staff,

        @Schema(description = "진행 중 행사. 가까운 날짜부터", requiredMode = REQUIRED)
        List<OrganizerPageEventResponse> ongoingEvents,

        @Schema(description = "지난 행사. 최근 것부터", requiredMode = REQUIRED)
        List<OrganizerPageEventResponse> pastEvents) {

    static OrganizerPageResponse from(OrganizerPageResult result) {
        return new OrganizerPageResponse(result.organizerId(), result.name(), result.introduction(), result.snsLinks(), result.logoUrl(),
                new InitialAvatarResponse(result.initial(), result.paletteIndex()), result.closed(),
                result.staff().stream()
                        .map(staff -> new OrganizerPageStaffResponse(staff.staffAccountId(), staff.nickname(), StaffRoleCode.from(staff.role())))
                        .toList(),
                eventsOf(result.ongoingEvents()), eventsOf(result.pastEvents()));
    }

    private static List<OrganizerPageEventResponse> eventsOf(List<OrganizerPageResult.PageEvent> events) {
        return events.stream().map(event -> new OrganizerPageEventResponse(event.publicAddress(), event.title(), event.posterUrl(),
                event.firstDate(), event.lastDate(), event.venueName())).toList();
    }

    @Schema(description = "주최자 페이지의 운영진 한 명")
    public record OrganizerPageStaffResponse(
            @Schema(description = "운영진 계정 id. 운영진 프로필의 주소다", example = "5", requiredMode = REQUIRED)
            long staffAccountId,

            @Schema(description = "닉네임", example = "조용한고래", requiredMode = REQUIRED)
            String nickname,

            @Schema(description = "역할", requiredMode = REQUIRED)
            StaffRoleCode role) {
    }

    @Schema(description = "주최자 페이지의 행사 하나")
    public record OrganizerPageEventResponse(
            @Schema(description = "행사의 공개 주소", example = "k3x9m2p7qa", requiredMode = REQUIRED)
            String publicAddress,

            @Schema(description = "제목", example = "여름의 끝", requiredMode = REQUIRED)
            String title,

            @Schema(description = "포스터. 없으면 null", requiredMode = NOT_REQUIRED, nullable = true)
            String posterUrl,

            @Schema(description = "첫 날짜. 취소된 회차는 뺀다", example = "2026-03-10", requiredMode = REQUIRED)
            LocalDate firstDate,

            @Schema(description = "마지막 날짜. 취소된 회차는 뺀다", example = "2026-03-22", requiredMode = REQUIRED)
            LocalDate lastDate,

            @Schema(description = "장소 이름", example = "대학로 소극장 늘봄", requiredMode = REQUIRED)
            String venueName) {
    }
}
