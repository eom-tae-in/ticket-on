package com.ticketon.application.booking.port.in;

import com.ticketon.domain.event.EventPreviewToken;
import com.ticketon.domain.event.EventPublicAddress;
import com.ticketon.domain.event.EventViewingPass;
import java.util.Objects;

/**
 * 행사 상세를 연다.
 *
 * @param viewingPass  암호를 맞힌 열람 허용. 없으면 null
 * @param previewToken 미리보기 링크의 열쇠. 미리보기 링크가 아니면 null
 */
public record GetPublicEventQuery(EventPublicAddress publicAddress, EventViewingPass viewingPass, EventPreviewToken previewToken) {

    public GetPublicEventQuery {
        Objects.requireNonNull(publicAddress, "publicAddress");
    }
}
