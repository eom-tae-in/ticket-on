package com.ticketon.api.admin;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.api.validation.FilledText;
import com.ticketon.domain.policy.ProposedPolicy;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.OffsetDateTime;

/** 대신 취소 문의 등록 요청. */
@Schema(description = "대신 취소 문의 등록")
public record RegisterCancellationInquiryRequest(
        @Schema(description = "문의 메일이 도착한 시각", example = "2027-03-12T23:55:00+09:00", requiredMode = REQUIRED)
        @NotNull(message = "문의 메일이 도착한 시각을 입력해 주세요.")
        OffsetDateTime inquiredAt,

        @Schema(description = "관객이 겪었다고 한 오류", example = "23:50에 취소를 눌렀는데 오류가 났습니다.", requiredMode = REQUIRED)
        @FilledText(message = "오류 내용을 입력해 주세요.")
        @Size(max = ProposedPolicy.ADMIN_ACTION_REASON_MAXIMUM_LENGTH, message = "오류 내용은 {max}자까지 적을 수 있습니다.")
        String errorDescription) {
}
