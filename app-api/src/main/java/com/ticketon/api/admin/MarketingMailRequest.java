package com.ticketon.api.admin;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.api.validation.FilledText;
import com.ticketon.domain.notification.MarketingMail;
import com.ticketon.domain.policy.ProposedPolicy;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** 관리자가 쓴 광고 메일. */
@Schema(description = "광고 메일 — 제목의 (광고), 보낸 곳, 수신 거부 링크는 서버가 붙인다")
public record MarketingMailRequest(
        @Schema(description = "제목. 앞에 (광고)를 적으면 떼고 다시 붙인다", example = "3월에 새로 열린 공연 6편", requiredMode = REQUIRED)
        @FilledText(message = "제목을 입력해 주세요.")
        @Pattern(regexp = "(?s)(?!\\s*(\\(광고\\)\\s*)+$).*", message = "제목을 입력해 주세요.")
        @Size(max = ProposedPolicy.MARKETING_MAIL_TITLE_MAXIMUM_LENGTH, message = "제목은 {max}자까지 적을 수 있습니다.")
        String title,

        @Schema(description = "본문", requiredMode = REQUIRED)
        @FilledText(message = "본문을 입력해 주세요.")
        @Size(max = ProposedPolicy.MARKETING_MAIL_BODY_MAXIMUM_LENGTH, message = "본문은 {max}자까지 적을 수 있습니다.")
        String body) {

    MarketingMail toMail() {
        return new MarketingMail(title, body);
    }
}
