package com.ticketon.api.checkin;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

@Schema(description = "검표 계정 비밀번호 재발급 요청")
public record ReissueCheckinPasswordRequest(
        @Schema(description = "로그인된 태블릿이 전부 끊긴다는 경고를 확인했는지. 오늘 회차가 있을 때만 본다", requiredMode = REQUIRED)
        @NotNull(message = "경고를 확인했는지 알려 주세요.")
        Boolean disconnectConfirmed) {
}
