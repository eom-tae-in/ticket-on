package com.ticketon.api.security;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * CSRF 토큰 받기 — 로그인 쿠키가 영역마다 따로라 토큰도 영역마다 따로 받는다({@link LoginArea}).
 * <p>
 * 토큰은 그 영역의 세션에 둔다. 세션이 없으면 만들어지고 쿠키가 함께 내려간다. 그래서 화면은 상태를 바꾸는 요청을 처음 보낼 때 받는다 —
 * 보기만 하는 사람마다 세션이 쌓이지 않게.
 */
@RestController
@Tag(name = "CSRF 토큰", description = "상태를 바꾸는 요청에 실을 토큰 — 영역마다 따로 받는다 (docs/16 \"서버와 연결\")")
public class CsrfTokenController {

    private static final String DESCRIPTION = "이 영역(주소)의 POST · PUT · PATCH · DELETE 요청에 응답의 headerName 머리글로 token을 싣는다. "
            + "이 영역에서 로그인하거나 로그아웃하면 전에 받은 토큰은 버려지므로 다시 받는다. 토큰이 없거나 맞지 않으면 403 ACCESS_DENIED다.";

    @Operation(summary = "관객 영역 CSRF 토큰", description = DESCRIPTION + " 공개 경로(/api/public)의 요청에도 이 토큰을 쓴다.")
    @GetMapping("/api/auth/audience/csrf-token")
    public CsrfTokenResponse getAudienceCsrfToken(@Parameter(hidden = true) CsrfToken csrfToken) {
        return responseOf(csrfToken);
    }

    @Operation(summary = "주최 영역 CSRF 토큰", description = DESCRIPTION)
    @GetMapping("/api/auth/staff/csrf-token")
    public CsrfTokenResponse getStaffCsrfToken(@Parameter(hidden = true) CsrfToken csrfToken) {
        return responseOf(csrfToken);
    }

    @Operation(summary = "관리자 영역 CSRF 토큰", description = DESCRIPTION)
    @GetMapping("/api/auth/admin/csrf-token")
    public CsrfTokenResponse getAdminCsrfToken(@Parameter(hidden = true) CsrfToken csrfToken) {
        return responseOf(csrfToken);
    }

    @Operation(summary = "검표 로그인 CSRF 토큰", description = DESCRIPTION
            + " 검표 로그인 · 로그아웃(/api/auth/checkin)에 쓴다. 검표 화면의 요청에는 /api/checkin/csrf-token을 쓴다.")
    @GetMapping("/api/auth/checkin/csrf-token")
    public CsrfTokenResponse getCheckinCsrfToken(@Parameter(hidden = true) CsrfToken csrfToken) {
        return responseOf(csrfToken);
    }

    @Operation(summary = "검표 화면 CSRF 토큰", description = "검표 화면(/api/checkin)의 요청에 쓴다. 검표 로그인이 없으면 주최 로그인으로 연 화면의 "
            + "토큰이다. 둘 다 없으면 401이다.")
    @GetMapping("/api/checkin/csrf-token")
    public CsrfTokenResponse getCheckinScreenCsrfToken(@Parameter(hidden = true) CsrfToken csrfToken) {
        return responseOf(csrfToken);
    }

    private static CsrfTokenResponse responseOf(CsrfToken csrfToken) {
        return new CsrfTokenResponse(csrfToken.getHeaderName(), csrfToken.getToken());
    }
}
