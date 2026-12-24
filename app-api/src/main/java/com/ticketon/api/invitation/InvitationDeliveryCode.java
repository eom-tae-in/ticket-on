package com.ticketon.api.invitation;

import com.ticketon.domain.invitation.InvitationDelivery;

/** 초대권 전달 수단의 API 이름. */
public enum InvitationDeliveryCode {

    /** 링크 복사 — 주최자가 직접 전한다. */
    COPY_LINK,

    SMS,

    EMAIL;

    InvitationDelivery toDelivery() {
        return switch (this) {
            case COPY_LINK -> InvitationDelivery.COPY_LINK;
            case SMS -> InvitationDelivery.SMS;
            case EMAIL -> InvitationDelivery.EMAIL;
        };
    }
}
