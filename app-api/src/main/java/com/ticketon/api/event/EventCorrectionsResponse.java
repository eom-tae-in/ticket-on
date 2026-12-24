package com.ticketon.api.event;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.domain.event.EventCorrectionRequest;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.util.List;

/** 주최자가 받은, 끝나지 않은 수정 요청. */
@Schema(description = "관리자가 보낸 수정 요청")
public record EventCorrectionsResponse(
        @ArraySchema(arraySchema = @Schema(description = "끝나지 않은 요청 — 요청한 순서. 없으면 빈 목록", requiredMode = REQUIRED))
        List<OpenEventCorrection> corrections) {

    static EventCorrectionsResponse from(List<EventCorrectionRequest> corrections) {
        return new EventCorrectionsResponse(corrections.stream()
                .map(correction -> new OpenEventCorrection(correction.id().orElseThrow(), EventCorrectionTargetCode.from(correction.target()),
                        correction.content(), correction.dueDate(), correction.fixedAt().isPresent()))
                .toList());
    }

    /** 수정 요청 하나. */
    @Schema(description = "수정 요청 하나")
    public record OpenEventCorrection(
            @Schema(description = "수정 요청 id", example = "7", requiredMode = REQUIRED)
            long correctionId,

            @Schema(description = "고칠 곳", requiredMode = REQUIRED)
            EventCorrectionTargetCode target,

            @Schema(description = "요청 내용", example = "소개에 적힌 개인 전화번호를 지워 주세요.", requiredMode = REQUIRED)
            String content,

            @Schema(description = "기한 — 그날까지", example = "2027-03-14", requiredMode = REQUIRED)
            LocalDate dueDate,

            @Schema(description = "[수정 완료]를 눌러 관리자의 확인을 기다리는지", requiredMode = REQUIRED)
            boolean fixed) {
    }
}
