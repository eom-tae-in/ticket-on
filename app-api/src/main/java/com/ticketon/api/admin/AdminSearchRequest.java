package com.ticketon.api.admin;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.api.validation.FilledText;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

/** 관리자가 사람이나 예매를 찾으며 적는 것. 이메일과 전화번호가 주소 기록에 남지 않게 본문으로 받는다. */
@Schema(description = "관리자가 찾는 것")
public record AdminSearchRequest(
        @Schema(description = "찾는 값", example = "haneul@example.com", requiredMode = REQUIRED)
        @FilledText(message = "찾을 값을 입력해 주세요.")
        @Size(max = 254, message = "찾을 값은 {max}자까지 적을 수 있습니다.")
        String keyword) {
}
