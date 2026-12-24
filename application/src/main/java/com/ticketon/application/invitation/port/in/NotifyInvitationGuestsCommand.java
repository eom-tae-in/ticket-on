package com.ticketon.application.invitation.port.in;

import com.ticketon.domain.notification.NotificationContent;
import com.ticketon.domain.notification.NotificationKind;
import java.util.List;
import java.util.Objects;

/**
 * 초대권 받는 사람에게 알리기 입력.
 *
 * @param invitationIds 알릴 초대권
 * @param kind          알림 종류 — 예매한 관객에게 보내는 것과 같은 종류(회차 취소 · 연기 등)
 * @param content       보낼 글
 * @param summary       직접 알려야 할 때 주최자 화면에 띄울 한 줄 — "3월 14일(일) 19:00 회차 취소"
 */
public record NotifyInvitationGuestsCommand(List<Long> invitationIds, NotificationKind kind, NotificationContent content, String summary) {

    public NotifyInvitationGuestsCommand {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(content, "content");
        Objects.requireNonNull(summary, "summary");
        invitationIds = List.copyOf(invitationIds);
    }
}
