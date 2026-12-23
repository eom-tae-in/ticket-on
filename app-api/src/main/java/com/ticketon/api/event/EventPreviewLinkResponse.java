package com.ticketon.api.event;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.application.event.port.in.EventPreviewLinkResult;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 미리보기 링크의 재료. 작성 중 행사를 볼 자격이라 문자열로 바꾸면 가린다.
 *
 * @param publicAddress 행사 공개 주소
 * @param previewToken  미리보기 열쇠
 */
@Schema(description = "미리보기 링크의 재료 — 화면이 관객 행사 주소에 열쇠를 붙여 링크를 만든다")
public record EventPreviewLinkResponse(
        @Schema(description = "행사 공개 주소", example = "Xb3kQ9-_mN2pL7vR4tY8wZ1aC5dE6fG0", requiredMode = REQUIRED)
        String publicAddress,

        @Schema(description = "미리보기 열쇠 — 추측할 수 없는 URL 안전 문자 32자. 행사마다 하나라 다시 불러도 같다",
                example = "Qw4eR7tY1uI0oP3aS6dF9gH2jK5lZ8xC", requiredMode = REQUIRED)
        String previewToken) {

    static EventPreviewLinkResponse from(EventPreviewLinkResult result) {
        return new EventPreviewLinkResponse(result.publicAddress().value(), result.token().value());
    }

    @Override
    public String toString() {
        return "EventPreviewLinkResponse[publicAddress=****, previewToken=****]";
    }
}
