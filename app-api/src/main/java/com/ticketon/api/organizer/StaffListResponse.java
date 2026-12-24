package com.ticketon.api.organizer;

import static com.ticketon.api.organizer.OrganizerApplicationUnderReviewResponse.koreanTime;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.NOT_REQUIRED;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.application.organizer.port.in.StaffListResult;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * 운영진 목록 — 운영진 관리 화면(docs/13 "운영진 관리 — 운영진 목록 (소유자 · 운영자)"). 실명은 담지 않고, 이메일과 초대는 소유자에게만 담는다.
 *
 * @param members     지금 운영진 — 소유자가 먼저
 * @param invitations 답을 기다리는 초대 — 소유자에게만
 */
@Schema(description = "운영진 목록")
public record StaffListResponse(
        @Schema(description = "지금 운영진 — 소유자가 먼저, 나머지는 지금 역할로 소속된 순서. 나간 사람은 빠진다", requiredMode = REQUIRED)
        List<StaffMember> members,

        @Schema(description = "답을 기다리는 초대 — 먼저 보낸 것부터. 소유자가 볼 때만 담기고 운영자에게는 늘 빈 목록이다. 유효 기간이 지났거나 취소한 "
                + "초대는 빠진다", requiredMode = REQUIRED)
        List<StaffInvitationResponse> invitations) {

    static StaffListResponse from(StaffListResult result) {
        return new StaffListResponse(result.members().stream()
                .map(member -> new StaffMember(member.staffAccountId(), member.nickname(),
                        member.email().orElse(null), StaffRoleCode.from(member.role()), koreanTime(member.since())))
                .toList(), result.invitations().stream().map(StaffInvitationResponse::from).toList());
    }

    /**
     * @param staffAccountId 운영진 계정 id
     * @param nickname       닉네임
     * @param email          운영진 로그인 이메일 — 소유자가 볼 때만
     * @param role           그 주최자에서의 역할
     * @param since          지금 역할로 소속된 일시 — 한국 시각
     */
    @Schema(description = "운영진 한 사람")
    public record StaffMember(
            @Schema(description = "운영진 계정 id — 내보낼 때 쓴다", example = "4", requiredMode = REQUIRED)
            long staffAccountId,

            @Schema(description = "닉네임 — 실명 대신 보인다", example = "푸른바람", requiredMode = REQUIRED)
            String nickname,

            @Schema(description = "운영진 로그인 이메일 — 소유자가 볼 때만 있고, 운영자에게는 null", example = "wind@example.com",
                    requiredMode = NOT_REQUIRED, nullable = true)
            String email,

            @Schema(description = "그 주최자에서의 역할", requiredMode = REQUIRED)
            StaffRoleCode role,

            @Schema(description = "지금 역할로 소속된 일시 — 한국 시각(+09:00)", example = "2026-10-16T21:00:00+09:00",
                    requiredMode = REQUIRED)
            OffsetDateTime since) {
    }
}
