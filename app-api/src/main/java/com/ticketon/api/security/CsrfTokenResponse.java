package com.ticketon.api.security;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import io.swagger.v3.oas.annotations.media.Schema;

/** 상태를 바꾸는 요청에 실을 CSRF 토큰. */
@Schema(description = "CSRF 토큰 — 상태를 바꾸는 요청(POST · PUT · PATCH · DELETE)의 머리글에 싣는다")
public record CsrfTokenResponse(
        @Schema(description = "토큰을 실을 머리글 이름", example = "X-CSRF-TOKEN", requiredMode = REQUIRED)
        String headerName,

        @Schema(description = "토큰. 그 영역에서 로그인하거나 로그아웃하면 새로 받는다", requiredMode = REQUIRED)
        String token) {
}
