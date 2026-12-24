package com.ticketon.api.eventchange;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.api.eventchange.VenueMoveResponse.VenueResponse;
import com.ticketon.application.eventchange.port.in.VenueChangeFormResult;
import com.ticketon.application.eventchange.port.in.VenueChangeFormResult.MovingSession;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/** 장소 변경 신청 화면. */
@Schema(description = "장소 변경 신청 화면")
public record VenueChangeFormResponse(
        @Schema(description = "지금 장소", requiredMode = REQUIRED)
        VenueResponse current,
        @Schema(description = "승인이 필요한지. 아니면 설정의 기본 정보에서 바로 고친다", requiredMode = REQUIRED)
        boolean needsApproval,
        @ArraySchema(arraySchema = @Schema(description = "옮겨 가는 회차 — 이른 순", requiredMode = REQUIRED))
        List<MovingSessionResponse> sessions,
        @Schema(description = "그 회차들에 쓸 수 있는 예매 티켓 수", example = "140", requiredMode = REQUIRED)
        int bookingTickets,
        @Schema(description = "그 회차들에 쓸 수 있는 초대권 티켓 수", example = "6", requiredMode = REQUIRED)
        int invitationTickets,
        @Schema(description = "장소 변경 신청이 이미 승인을 기다리는지", requiredMode = REQUIRED)
        boolean alreadyPending) {

    static VenueChangeFormResponse from(VenueChangeFormResult result) {
        return new VenueChangeFormResponse(VenueResponse.from(result.current()), result.needsApproval(),
                result.sessions().stream().map(MovingSessionResponse::from).toList(), result.bookingTickets(), result.invitationTickets(),
                result.alreadyPending());
    }

    /** 옮겨 가는 회차. */
    @Schema(description = "옮겨 가는 회차")
    public record MovingSessionResponse(
            @Schema(description = "회차 id", example = "12", requiredMode = REQUIRED)
            long sessionId,
            @Schema(description = "지금 일시", requiredMode = REQUIRED)
            SessionDateTimeResponse current,
            @Schema(description = "아직 시작하지 않아 일시도 함께 바꿀 수 있는지", requiredMode = REQUIRED)
            boolean movable) {

        private static MovingSessionResponse from(MovingSession session) {
            return new MovingSessionResponse(session.sessionId(), SessionDateTimeResponse.from(session.current()), session.movable());
        }
    }
}
