package com.ticketon.api.account;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * 지금 로그인할 수 있는 카카오·구글 제공자.
 *
 * @param providers 서버에 키가 있는 제공자. 화면에 보일 순서다. 없으면 빈 목록이고, 화면은 "또는" 아래 칸을 보이지 않는다.
 */
@Schema(description = "지금 로그인할 수 있는 카카오·구글 제공자")
public record OAuthProvidersResponse(
        @Schema(description = "제공자 — 화면에 보일 순서. 없으면 빈 목록", requiredMode = REQUIRED)
        List<OAuthProviderCode> providers) {

    public OAuthProvidersResponse {
        providers = List.copyOf(providers);
    }
}
