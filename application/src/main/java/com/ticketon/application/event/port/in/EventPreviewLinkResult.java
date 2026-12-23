package com.ticketon.application.event.port.in;

import com.ticketon.domain.event.EventPreviewToken;
import com.ticketon.domain.event.EventPublicAddress;
import java.util.Objects;

/**
 * 미리보기 링크의 재료 — 화면이 관객 행사 주소에 열쇠를 붙여 링크를 만든다.
 *
 * @param publicAddress 행사 공개 주소
 * @param token         미리보기 열쇠
 */
public record EventPreviewLinkResult(EventPublicAddress publicAddress, EventPreviewToken token) {

    public EventPreviewLinkResult {
        Objects.requireNonNull(publicAddress, "publicAddress");
        Objects.requireNonNull(token, "token");
    }
}
