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
 * @param byAdmin      관리자가 여는지. 비공개 · 작성 중 · 내린 행사도 미리보기로 열린다(docs/03 "전환")
 */
public record GetPublicEventQuery(EventPublicAddress publicAddress, EventViewingPass viewingPass, EventPreviewToken previewToken, boolean byAdmin) {

    public GetPublicEventQuery {
        Objects.requireNonNull(publicAddress, "publicAddress");
    }

    public static GetPublicEventQuery byAdmin(EventPublicAddress publicAddress) {
        return new GetPublicEventQuery(publicAddress, null, null, true);
    }
}
