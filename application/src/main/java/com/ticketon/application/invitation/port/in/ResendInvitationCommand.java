package com.ticketon.application.invitation.port.in;

import com.ticketon.application.organizer.port.in.ActingStaff;
import com.ticketon.domain.invitation.InvitationDelivery;
import com.ticketon.domain.notification.ContactPoint;
import java.util.Objects;
import java.util.Optional;

/**
 * 초대권 링크 다시 보내기 입력.
 *
 * @param actingStaff  보내는 운영진과 주최자
 * @param eventId      행사 id
 * @param invitationId 초대권 id
 * @param delivery     문자 또는 이메일
 * @param contact      새로 적은 연락처. 비어 있으면 적어 둔 연락처로 보낸다
 */
public record ResendInvitationCommand(ActingStaff actingStaff, long eventId, long invitationId, InvitationDelivery delivery,
        Optional<ContactPoint> contact) {

    public ResendInvitationCommand {
        Objects.requireNonNull(actingStaff, "actingStaff");
        Objects.requireNonNull(contact, "contact");
        if (delivery.channel().isEmpty()) {
            throw new IllegalArgumentException("다시 보내는 수단은 문자나 이메일입니다: " + delivery);
        }
    }
}
