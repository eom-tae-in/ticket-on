package com.ticketon.api.eventchange;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.application.eventchange.port.in.ReassignmentResult;
import com.ticketon.application.eventchange.port.in.ReassignmentResult.ReassignedGroup;
import com.ticketon.application.eventchange.port.in.ReassignmentResult.SeatShortage;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/** 재배정 안. */
@Schema(description = "재배정 안")
public record ReassignmentResponse(
        @ArraySchema(arraySchema = @Schema(description = "예매 건 · 초대권마다 옮겨 갈 자리 — 회차, 원래 앞자리 순", requiredMode = REQUIRED))
        List<ReassignedGroupResponse> groups,
        @ArraySchema(arraySchema = @Schema(description = "자리가 모자란 곳. 있으면 신청하거나 승인할 수 없다", requiredMode = REQUIRED))
        List<SeatShortageResponse> shortages) {

    public static ReassignmentResponse from(ReassignmentResult result) {
        return new ReassignmentResponse(result.groups().stream().map(ReassignedGroupResponse::from).toList(),
                result.shortages().stream().map(SeatShortageResponse::from).toList());
    }

    /** 한 예매 건이나 초대권의 한 회차 자리. */
    @Schema(description = "한 예매 건이나 초대권의 한 회차 자리")
    public record ReassignedGroupResponse(
            @Schema(description = "초대권인지. 아니면 예매다", requiredMode = REQUIRED)
            boolean invitation,
            @Schema(description = "예매번호 · 초대권 번호의 뒷자리", example = "...0091", requiredMode = REQUIRED)
            String number,
            @Schema(description = "회차 id", example = "12", requiredMode = REQUIRED)
            long sessionId,
            @Schema(description = "회차 일시", requiredMode = REQUIRED)
            SessionDateTimeResponse session,
            @Schema(description = "구역 — 바뀌지 않는다", example = "R석", requiredMode = REQUIRED)
            String zoneName,
            @ArraySchema(arraySchema = @Schema(description = "좌석", requiredMode = REQUIRED))
            List<ReassignedSeatResponse> seats) {

        private static ReassignedGroupResponse from(ReassignedGroup group) {
            return new ReassignedGroupResponse(group.invitation(), group.number(), group.sessionId(), SessionDateTimeResponse.from(group.session()),
                    group.zoneName(), group.seats().stream()
                            .map(seat -> new ReassignedSeatResponse(seat.ticketId(), seat.oldSeat(), seat.newSeatId(), seat.newSeat())).toList());
        }
    }

    /** 티켓 하나가 옮겨 가는 자리. */
    @Schema(description = "티켓 하나가 옮겨 가는 자리")
    public record ReassignedSeatResponse(
            @Schema(description = "티켓 id", example = "301", requiredMode = REQUIRED)
            long ticketId,
            @Schema(description = "지금 좌석", example = "4열 5번", requiredMode = REQUIRED)
            String oldSeat,
            @Schema(description = "새 좌석 id", example = "9001", requiredMode = REQUIRED)
            long newSeatId,
            @Schema(description = "새 좌석", example = "3열 7번", requiredMode = REQUIRED)
            String newSeat) {
    }

    /** 자리가 모자란 회차와 구역. */
    @Schema(description = "자리가 모자란 회차와 구역")
    public record SeatShortageResponse(
            @Schema(description = "회차 id", example = "12", requiredMode = REQUIRED)
            long sessionId,
            @Schema(description = "회차 일시", requiredMode = REQUIRED)
            SessionDateTimeResponse session,
            @Schema(description = "구역", example = "R석", requiredMode = REQUIRED)
            String zoneName,
            @Schema(description = "옮겨야 하는 티켓 수", example = "52", requiredMode = REQUIRED)
            int tickets,
            @Schema(description = "새 배치도의 좌석 수", example = "40", requiredMode = REQUIRED)
            int seats) {

        private static SeatShortageResponse from(SeatShortage shortage) {
            return new SeatShortageResponse(shortage.sessionId(), SessionDateTimeResponse.from(shortage.session()), shortage.zoneName(),
                    shortage.tickets(), shortage.seats());
        }
    }
}
