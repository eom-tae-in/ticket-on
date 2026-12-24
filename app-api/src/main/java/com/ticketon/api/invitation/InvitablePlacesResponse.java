package com.ticketon.api.invitation;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.application.invitation.port.in.InvitablePlacesResult;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/** 초대에 쓸 수 있는 자리. */
@Schema(description = "지금 초대에 쓸 수 있는 자리")
public record InvitablePlacesResponse(
        @Schema(description = "쓸 수 있는 좌석 id. 회차를 여럿 골랐으면 비어 있다", requiredMode = REQUIRED) List<Long> seatIds,
        @Schema(description = "수량형 구역마다 초대할 수 있는 사람 수", requiredMode = REQUIRED) List<InvitableZoneResponse> quantityZones) {

    static InvitablePlacesResponse from(InvitablePlacesResult result) {
        return new InvitablePlacesResponse(result.seatIds(), result.quantityZones().stream()
                .map(zone -> new InvitableZoneResponse(zone.zoneId(), zone.headcount()))
                .toList());
    }

    /** 수량형 구역 하나. */
    @Schema(description = "수량형 구역의 초대할 수 있는 사람 수")
    public record InvitableZoneResponse(
            @Schema(description = "구역 id", example = "3", requiredMode = REQUIRED) long zoneId,
            @Schema(description = "초대할 수 있는 사람 수 — 회차를 여럿 골랐으면 가장 적은 날의 수", example = "20", requiredMode = REQUIRED)
            int headcount) {
    }
}
