package com.ticketon.api.invitation;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.application.invitation.port.in.IssuedInvitationResult;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/** 발권한 초대권. */
@Schema(description = "발권한 초대권 — 개별이면 받는 사람마다 하나, 단체면 하나")
public record IssuedInvitationsResponse(
        @Schema(description = "초대권", requiredMode = REQUIRED) List<IssuedInvitationResponse> invitations) {

    static IssuedInvitationsResponse from(List<IssuedInvitationResult> results) {
        return new IssuedInvitationsResponse(results.stream()
                .map(result -> new IssuedInvitationResponse(result.invitationId(), result.recipient(), result.ticketCount(), result.link()))
                .toList());
    }

    /** 초대권 하나. */
    @Schema(description = "발권한 초대권 하나")
    public record IssuedInvitationResponse(
            @Schema(description = "초대권 id", example = "55", requiredMode = REQUIRED) long invitationId,
            @Schema(description = "받는 사람 / 용도", example = "○○기업", requiredMode = REQUIRED) String recipient,
            @Schema(description = "장수", example = "10", requiredMode = REQUIRED) int ticketCount,
            @Schema(description = "받는 사람에게 보낼 링크", example = "https://ticketon.example/i/9fK2…", requiredMode = REQUIRED) String link) {
    }
}
