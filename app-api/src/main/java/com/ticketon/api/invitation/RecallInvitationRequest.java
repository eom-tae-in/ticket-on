package com.ticketon.api.invitation;

import static com.ticketon.api.invitation.InvitationController.INVALID_ID_MESSAGE;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.NOT_REQUIRED;

import com.ticketon.application.invitation.port.in.RecallInvitationCommand;
import com.ticketon.application.organizer.port.in.ActingStaff;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 초대권 회수 요청.
 *
 * @param ticketIds 회수할 티켓. 비우면 남은 티켓 전부
 */
@Schema(description = "초대권 회수")
public record RecallInvitationRequest(
        @ArraySchema(arraySchema = @Schema(description = "회수할 티켓 id. 비우면 남은 티켓 전부", requiredMode = NOT_REQUIRED, nullable = true),
                schema = @Schema(example = "9001"))
        List<@NotNull(message = INVALID_ID_MESSAGE) @Positive(message = INVALID_ID_MESSAGE) Long> ticketIds) {

    RecallInvitationCommand toCommand(ActingStaff actingStaff, long eventId, long invitationId) {
        return new RecallInvitationCommand(actingStaff, eventId, invitationId, ticketIds == null ? Set.of() : new LinkedHashSet<>(ticketIds));
    }
}
