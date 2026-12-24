package com.ticketon.api.admin;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.api.validation.FilledText;
import com.ticketon.domain.policy.ProposedPolicy;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

/** 비사업자 주최자 정보 제공 요청 등록. */
@Schema(description = "주최자 정보 제공 요청 등록")
public record RegisterInformationRequestRequest(
        @Schema(description = "요청한 곳", example = "전자거래분쟁조정위원회", requiredMode = REQUIRED)
        @FilledText(message = "요청한 곳을 입력해 주세요.")
        @Size(max = ProposedPolicy.INFORMATION_REQUESTER_MAXIMUM_LENGTH, message = "요청한 곳은 {max}자까지 적을 수 있습니다.")
        String requester,

        @Schema(description = "사건번호. 없으면 비운다", example = "2027-00000", nullable = true)
        @Size(max = ProposedPolicy.INFORMATION_REQUESTER_MAXIMUM_LENGTH, message = "사건번호는 {max}자까지 적을 수 있습니다.")
        String caseNumber) {
}
