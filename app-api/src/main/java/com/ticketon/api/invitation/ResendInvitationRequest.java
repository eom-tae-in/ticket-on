package com.ticketon.api.invitation;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.NOT_REQUIRED;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.api.account.EmailAddressFormat;
import com.ticketon.api.account.PhoneNumberFormat;
import com.ticketon.application.invitation.port.in.ResendInvitationCommand;
import com.ticketon.application.organizer.port.in.ActingStaff;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;

/**
 * 초대권 링크 다시 보내기 요청.
 *
 * @param delivery    문자 또는 이메일
 * @param email       새 이메일
 * @param phoneNumber 새 휴대폰 번호
 */
@Schema(description = "초대권 링크 다시 보내기")
public record ResendInvitationRequest(
        @Schema(description = "전달 수단 — 문자 또는 이메일", example = "SMS", requiredMode = REQUIRED)
        @NotNull(message = "전달 수단을 골라 주세요.")
        InvitationDeliveryCode delivery,

        @Schema(description = "새로 적은 이메일. 이메일과 휴대폰 번호를 둘 다 비우면 적어 둔 연락처로 보낸다", example = "press@example.com",
                requiredMode = NOT_REQUIRED, nullable = true)
        @EmailAddressFormat
        String email,

        @Schema(description = "새로 적은 휴대폰 번호", example = "010-1234-5678", requiredMode = NOT_REQUIRED, nullable = true)
        @PhoneNumberFormat
        String phoneNumber) {

    @AssertTrue(message = "문자나 이메일을 골라 주세요.")
    @Schema(hidden = true)
    public boolean isDeliverySendable() {
        return delivery != InvitationDeliveryCode.COPY_LINK;
    }

    ResendInvitationCommand toCommand(ActingStaff actingStaff, long eventId, long invitationId) {
        return new ResendInvitationCommand(actingStaff, eventId, invitationId, delivery.toDelivery(), InvitationContact.of(email, phoneNumber));
    }
}
