package com.ticketon.api.booking;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.application.booking.port.in.SharedTicketResult;
import com.ticketon.domain.ticket.ShareLinkInvalidReason;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 공유 링크 화면. 쓸 수 있는 링크면 face와 transferNotice가, 무효면 invalid가 있다.
 *
 * @param face           티켓 화면
 * @param transferNotice 양도 고지
 * @param invalid        무효가 된 까닭
 */
@Schema(description = "공유 링크 화면. 쓸 수 있는 링크면 face와 transferNotice가, 무효면 invalid가 있다")
public record SharedTicketResponse(
        @Schema(description = "티켓 화면. QR에는 주소의 열쇠를 담는다", nullable = true)
        TicketFaceResponse face,

        @Schema(description = "양도 고지", nullable = true)
        String transferNotice,

        @Schema(description = "무효가 된 까닭", nullable = true)
        InvalidResponse invalid) {

    static SharedTicketResponse from(SharedTicketResult result) {
        return switch (result) {
            case SharedTicketResult.Usable usable ->
                    new SharedTicketResponse(TicketFaceResponse.from(usable.face()), usable.transferNotice(), null);
            case SharedTicketResult.Invalid invalid -> new SharedTicketResponse(null, null, InvalidResponse.from(invalid.reason()));
        };
    }

    /**
     * 무효가 된 까닭.
     *
     * @param reason   까닭
     * @param title    제목
     * @param guidance 안내
     */
    @Schema(description = "무효가 된 까닭")
    public record InvalidResponse(
            @Schema(description = "까닭", requiredMode = REQUIRED)
            ShareLinkInvalidReasonCode reason,

            @Schema(description = "제목", example = "취소된 티켓입니다", requiredMode = REQUIRED)
            String title,

            @Schema(description = "안내. 행사가 끝났으면 없다", example = "예매하신 분께 확인해 주세요.", nullable = true)
            String guidance) {

        public static InvalidResponse from(ShareLinkInvalidReason reason) {
            return new InvalidResponse(ShareLinkInvalidReasonCode.from(reason), reason.title(), reason.guidance().orElse(null));
        }
    }
}
