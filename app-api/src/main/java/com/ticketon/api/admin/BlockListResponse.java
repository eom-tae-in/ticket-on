package com.ticketon.api.admin;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.application.admin.port.in.BlockListResult;
import com.ticketon.common.KoreanTime;
import com.ticketon.domain.organizer.StaffRole;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** 차단 목록({@link BlockListResult}). */
@Schema(description = "차단 목록 — 종류마다 최근 것부터")
public record BlockListResponse(
        @ArraySchema(arraySchema = @Schema(description = "영구 정지한 주최자", requiredMode = REQUIRED))
        List<BlockedOrganizerItem> organizers,

        @ArraySchema(arraySchema = @Schema(description = "그 주최자의 소유자와 가담한 운영자", requiredMode = REQUIRED))
        List<BlockedStaffItem> staff,

        @ArraySchema(arraySchema = @Schema(description = "이용 정지된 채 탈퇴한 관객의 번호. 다시 가입할 수 없다", requiredMode = REQUIRED))
        List<BlockedPhoneNumberItem> phoneNumbers) {

    static BlockListResponse from(BlockListResult result) {
        return new BlockListResponse(
                result.organizers().stream().map(organizer -> new BlockedOrganizerItem(organizer.organizerId(), organizer.name(), organizer.reason(),
                        organizer.contactPhone(), organizer.contactEmail(), dateOf(organizer.suspendedAt()))).toList(),
                result.staff().stream().map(staff -> new BlockedStaffItem(staff.block().id().orElseThrow(), staff.block().name(),
                        staff.organizerName(), staff.block().role() == StaffRole.OWNER, staff.block().email().value(),
                        dateOf(staff.block().blockedAt()))).toList(),
                result.phoneNumbers().stream().map(blocked -> new BlockedPhoneNumberItem(blocked.phoneNumber().digits(), dateOf(blocked.blockedAt())))
                        .toList());
    }

    private static LocalDate dateOf(Instant instant) {
        return KoreanTime.toDate(instant);
    }

    /** 영구 정지한 주최자. */
    @Schema(description = "차단 목록의 주최자")
    public record BlockedOrganizerItem(
            @Schema(description = "주최자 id", requiredMode = REQUIRED)
            long organizerId,

            @Schema(description = "주최자명", example = "가짜기획", requiredMode = REQUIRED)
            String name,

            @Schema(description = "정지 사유", example = "열리지 않은 공연 판매", requiredMode = REQUIRED)
            String reason,

            @Schema(description = "신청 때 받은 담당자 연락처", requiredMode = REQUIRED)
            String contactPhone,

            @Schema(description = "신청 때 받은 이메일", requiredMode = REQUIRED)
            String contactEmail,

            @Schema(description = "정지한 날", requiredMode = REQUIRED)
            LocalDate blockedOn) {
    }

    /** 차단한 사람. */
    @Schema(description = "차단 목록의 운영진")
    public record BlockedStaffItem(
            @Schema(description = "차단 기록 id", requiredMode = REQUIRED)
            long blockId,

            @Schema(description = "이름", example = "오하루", requiredMode = REQUIRED)
            String name,

            @Schema(description = "영구 정지한 주최자명", example = "가짜기획", requiredMode = REQUIRED)
            String organizerName,

            @Schema(description = "소유자였는지. 아니면 가담한 운영자다", requiredMode = REQUIRED)
            boolean owner,

            @Schema(description = "이메일 — 같은 이메일의 신청과 초대 수락을 막는다", requiredMode = REQUIRED)
            String email,

            @Schema(description = "차단한 날", requiredMode = REQUIRED)
            LocalDate blockedOn) {
    }

    /** 이용 정지된 채 탈퇴한 관객의 번호. */
    @Schema(description = "차단 목록의 관객 번호")
    public record BlockedPhoneNumberItem(
            @Schema(description = "번호 — 숫자만", example = "01000003333", requiredMode = REQUIRED)
            String phoneNumber,

            @Schema(description = "차단한 날", requiredMode = REQUIRED)
            LocalDate blockedOn) {
    }
}
