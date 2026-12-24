package com.ticketon.api.invitation;

import static com.ticketon.api.invitation.InvitationController.INVALID_ID_MESSAGE;
import static com.ticketon.application.invitation.port.in.IssueInvitationsCommand.MAX_TICKETS;
import static com.ticketon.domain.invitation.InvitationRecipient.MAX_LENGTH;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.NOT_REQUIRED;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.api.account.EmailAddressFormat;
import com.ticketon.api.account.PhoneNumberFormat;
import com.ticketon.api.validation.FilledText;
import com.ticketon.application.invitation.port.in.IssueInvitationsCommand;
import com.ticketon.application.invitation.port.in.IssueInvitationsCommand.Guest;
import com.ticketon.application.organizer.port.in.ActingStaff;
import com.ticketon.domain.invitation.InvitationRecipient;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.OptionalLong;

/**
 * 초대권 발권 요청.
 *
 * @param kind           개별 / 단체
 * @param sessionIds     초대할 회차
 * @param quantityZoneId 수량형으로 초대하면 그 구역
 * @param guests         받는 사람
 * @param delivery       전달 수단
 * @param confirmed      판매 대기의 확인 창에 동의했는지
 */
@Schema(description = "초대권 발권")
public record IssueInvitationsRequest(
        @Schema(description = "종류 — 개별은 받는 사람마다 한 장, 단체는 한 사람에게 여러 장", example = "GROUP", requiredMode = REQUIRED)
        @NotNull(message = "개별과 단체 중 하나를 골라 주세요.")
        InvitationKindCode kind,

        @ArraySchema(arraySchema = @Schema(description = "초대할 회차 — 지정석은 하나. 수량형은 날짜마다 하나씩 여럿을 고를 수 있다",
                requiredMode = REQUIRED), schema = @Schema(example = "101"))
        @NotEmpty(message = "회차를 골라 주세요.")
        List<@NotNull(message = INVALID_ID_MESSAGE) @Positive(message = INVALID_ID_MESSAGE) Long> sessionIds,

        @Schema(description = "수량형 구역에 초대하면 그 구역 id. 지정석이면 null", example = "3", requiredMode = NOT_REQUIRED, nullable = true)
        @Positive(message = INVALID_ID_MESSAGE)
        Long quantityZoneId,

        @ArraySchema(arraySchema = @Schema(description = "받는 사람 — 단체면 하나", requiredMode = REQUIRED))
        @NotEmpty(message = "받는 사람을 적어 주세요.")
        List<@NotNull(message = "받는 사람을 적어 주세요.") @Valid GuestRequest> guests,

        @Schema(description = "전달 수단 — 문자와 이메일은 받는 사람마다 그 연락처가 있어야 한다", example = "COPY_LINK", requiredMode = REQUIRED)
        @NotNull(message = "전달 수단을 골라 주세요.")
        InvitationDeliveryCode delivery,

        @Schema(description = "판매 대기에서 띄우는 수정 제한 확인에 동의했는지. 비우면 false", example = "false", requiredMode = NOT_REQUIRED,
                nullable = true)
        Boolean confirmed) {

    /** 받는 사람 하나. */
    @Schema(description = "초대권을 받는 사람")
    public record GuestRequest(
            @Schema(description = "받는 사람 / 용도 — 사람 이름이 아니어도 된다", example = "○○기업", requiredMode = REQUIRED)
            @FilledText(message = "받는 사람이나 용도를 적어 주세요.")
            @Size(max = MAX_LENGTH, message = "받는 사람 / 용도는 " + MAX_LENGTH + "자까지 적을 수 있습니다.")
            String recipient,

            @Schema(description = "이메일. 비워도 된다", example = "press@example.com", requiredMode = NOT_REQUIRED, nullable = true)
            @EmailAddressFormat
            String email,

            @Schema(description = "휴대폰 번호. 비워도 된다", example = "010-1234-5678", requiredMode = NOT_REQUIRED, nullable = true)
            @PhoneNumberFormat
            String phoneNumber,

            @ArraySchema(arraySchema = @Schema(description = "지정석이면 좌석 id. 수량형이면 비운다", requiredMode = NOT_REQUIRED,
                    nullable = true), schema = @Schema(example = "10001"))
            List<@NotNull(message = INVALID_ID_MESSAGE) @Positive(message = INVALID_ID_MESSAGE) Long> seatIds,

            @Schema(description = "수량형이면 사람 수. 지정석이면 비운다", example = "10", requiredMode = NOT_REQUIRED, nullable = true)
            @Positive(message = "사람 수는 1 이상이어야 합니다.")
            @Max(value = MAX_TICKETS, message = "한 번에 " + MAX_TICKETS + "장까지 발권할 수 있습니다.")
            Integer headcount) {

        int ticketCount() {
            return hasSeats() ? seatIds.size() : headcount == null ? 0 : headcount;
        }

        boolean hasSeats() {
            return seatIds != null && !seatIds.isEmpty();
        }

        Guest toGuest() {
            return new Guest(InvitationRecipient.of(recipient), InvitationContact.of(email, phoneNumber),
                    hasSeats() ? seatIds : List.of(), hasSeats() ? 0 : headcount);
        }
    }

    /** 지정석은 좌석으로, 수량형은 사람 수로 정한다. */
    @AssertTrue(message = "지정석은 좌석을, 수량형 구역은 사람 수를 정해 주세요.")
    @Schema(hidden = true)
    public boolean isPlaceChosenForEveryone() {
        return hasInvalidGuest() || guests.stream().allMatch(guest -> quantityZoneId == null
                ? guest.hasSeats() && guest.headcount() == null
                : !guest.hasSeats() && guest.headcount() != null);
    }

    @AssertTrue(message = "개별 초대는 받는 사람마다 한 장, 단체 초대는 받는 사람을 한 명 적어 주세요.")
    @Schema(hidden = true)
    public boolean isGuestCountMatchingKind() {
        return hasInvalidGuest() || kind == null
                || (kind == InvitationKindCode.GROUP ? guests.size() == 1 : guests.stream().allMatch(guest -> guest.ticketCount() <= 1));
    }

    @AssertTrue(message = "한 번에 " + MAX_TICKETS + "장까지 발권할 수 있습니다.")
    @Schema(hidden = true)
    public boolean isWithinMaximumTickets() {
        return hasInvalidGuest() || guests.stream().mapToLong(GuestRequest::ticketCount).sum() <= MAX_TICKETS;
    }

    @AssertTrue(message = "같은 좌석을 두 번 골랐습니다.")
    @Schema(hidden = true)
    public boolean isEverySeatChosenOnce() {
        if (hasInvalidGuest()) {
            return true;
        }
        List<Long> seatIds = guests.stream().filter(GuestRequest::hasSeats).flatMap(guest -> guest.seatIds().stream()).toList();
        return new HashSet<>(seatIds).size() == seatIds.size();
    }

    /** 받는 사람 칸이 비었으면 그 칸의 오류만 보인다. */
    private boolean hasInvalidGuest() {
        return guests == null || guests.stream().anyMatch(Objects::isNull);
    }

    IssueInvitationsCommand toCommand(ActingStaff actingStaff, long eventId) {
        return new IssueInvitationsCommand(actingStaff, eventId, kind.toKind(), new LinkedHashSet<>(sessionIds),
                quantityZoneId == null ? OptionalLong.empty() : OptionalLong.of(quantityZoneId),
                guests.stream().map(GuestRequest::toGuest).toList(), delivery.toDelivery(), Boolean.TRUE.equals(confirmed));
    }
}
