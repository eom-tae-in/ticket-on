package com.ticketon.domain.invitation;

import com.ticketon.domain.notification.ContactPoint;
import com.ticketon.domain.notification.NotificationChannel;
import java.util.Optional;

/** 초대권 링크를 전하는 수단(docs/09 "전달 수단"). 나중에 회차가 바뀌면 같은 수단으로 알린다. */
public enum InvitationDelivery {

    /** 링크 복사 — 늘 된다. 우리가 연락할 수단이 없어, 알릴 일이 생기면 주최자가 직접 알린다. */
    COPY_LINK(null),

    SMS(NotificationChannel.SMS),

    EMAIL(NotificationChannel.EMAIL);

    private final NotificationChannel channel;

    InvitationDelivery(NotificationChannel channel) {
        this.channel = channel;
    }

    /** 우리가 보내는 수단. 링크 복사면 비어 있다. */
    public Optional<NotificationChannel> channel() {
        return Optional.ofNullable(channel);
    }

    /** 이 수단으로 전할 수 있는지 — 문자 · 이메일은 그 연락처를 적었을 때만 된다. */
    boolean canReach(Optional<ContactPoint> contact) {
        return channel == null || contact.filter(point -> point.canReceiveBy(channel)).isPresent();
    }
}
