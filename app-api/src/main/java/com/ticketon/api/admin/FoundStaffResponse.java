package com.ticketon.api.admin;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.api.organizer.OrganizerStatusCode;
import com.ticketon.api.organizer.StaffRoleCode;
import com.ticketon.application.admin.query.FoundStaff;
import com.ticketon.common.KoreanTime;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.util.List;

/** 관리자가 찾은 운영진({@link FoundStaff}). */
@Schema(description = "관리자가 찾은 운영진")
public record FoundStaffResponse(
        @Schema(description = "운영진 계정 id", requiredMode = REQUIRED)
        long staffAccountId,

        @Schema(description = "닉네임", example = "푸른바람", requiredMode = REQUIRED)
        String nickname,

        @Schema(description = "이메일. 탈퇴했으면 null", nullable = true)
        String email,

        @Schema(description = "한 줄 소개. 없으면 null", nullable = true)
        String introduction,

        @ArraySchema(arraySchema = @Schema(description = "소속 — 지금 소속부터", requiredMode = REQUIRED))
        List<StaffAffiliationItem> affiliations) {

    static FoundStaffResponse from(FoundStaff staff) {
        return new FoundStaffResponse(staff.staffAccountId(), staff.nickname(), staff.email(), staff.introduction(),
                staff.affiliations().stream().map(affiliation -> new StaffAffiliationItem(affiliation.organizerId(), affiliation.organizerName(),
                        OrganizerStatusCode.from(affiliation.organizerStatus()), StaffRoleCode.from(affiliation.role()),
                        KoreanTime.toDate(affiliation.startedAt()),
                        affiliation.endedAt() == null ? null : KoreanTime.toDate(affiliation.endedAt()))).toList());
    }

    /** 소속 한 줄. */
    @Schema(description = "운영진의 소속 한 줄")
    public record StaffAffiliationItem(
            @Schema(description = "주최자 id", requiredMode = REQUIRED)
            long organizerId,

            @Schema(description = "주최자명", example = "극단 열두달", requiredMode = REQUIRED)
            String organizerName,

            @Schema(description = "주최자의 상태", requiredMode = REQUIRED)
            OrganizerStatusCode organizerStatus,

            @Schema(description = "역할", requiredMode = REQUIRED)
            StaffRoleCode role,

            @Schema(description = "시작한 날", requiredMode = REQUIRED)
            LocalDate startedOn,

            @Schema(description = "끝난 날. 지금 소속이면 null", nullable = true)
            LocalDate endedOn) {
    }
}
