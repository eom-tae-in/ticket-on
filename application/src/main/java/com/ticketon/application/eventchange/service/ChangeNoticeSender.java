package com.ticketon.application.eventchange.service;

import com.ticketon.application.eventchange.service.AffectedTickets.Affected;
import com.ticketon.application.eventchange.service.AffectedTickets.Booker;
import com.ticketon.application.invitation.port.in.NotifyInvitationGuestsCommand;
import com.ticketon.application.invitation.port.in.NotifyInvitationGuestsUseCase;
import com.ticketon.application.notification.port.in.SendNotificationCommand;
import com.ticketon.application.notification.port.in.SendNotificationUseCase;
import com.ticketon.domain.notification.NotificationContent;
import com.ticketon.domain.notification.NotificationKind;
import com.ticketon.domain.notification.NotificationRecipient;
import java.util.function.Function;
import org.springframework.stereotype.Component;

/** 바뀐 회차의 표를 가진 사람에게 알린다 — 관객은 한 사람에 하나, 초대권 받은 사람은 발권한 수단으로. 저장한 뒤 이어서 보낸다. */
@Component
class ChangeNoticeSender {

    private final AfterCommitExecution afterCommitExecution;
    private final SendNotificationUseCase sendNotificationUseCase;
    private final NotifyInvitationGuestsUseCase notifyInvitationGuestsUseCase;

    ChangeNoticeSender(AfterCommitExecution afterCommitExecution, SendNotificationUseCase sendNotificationUseCase,
            NotifyInvitationGuestsUseCase notifyInvitationGuestsUseCase) {
        this.afterCommitExecution = afterCommitExecution;
        this.sendNotificationUseCase = sendNotificationUseCase;
        this.notifyInvitationGuestsUseCase = notifyInvitationGuestsUseCase;
    }

    /**
     * 보낼 글.
     *
     * @param forBooker 관객에게 보낼 글 — 가진 표에 따라 다르다
     * @param forGuest  초대권 받은 사람에게 보낼 글
     * @param summary   주최자의 "직접 알려야 할 초대권"에 띄울 한 줄
     */
    record ChangeNotice(NotificationKind kind, Function<Booker, NotificationContent> forBooker, NotificationContent forGuest, String summary) {
    }

    void start(Affected affected, ChangeNotice notice) {
        String task = notice.summary() + " 알림";
        afterCommitExecution.run(task, () -> AfterCommitExecution.forEach(task, affected.bookers(),
                booker -> sendNotificationUseCase.send(new SendNotificationCommand(NotificationRecipient.audience(booker.audienceAccountId()),
                        notice.kind(), notice.forBooker().apply(booker)))));
        if (!affected.invitationIds().isEmpty()) {
            afterCommitExecution.run(task, () -> notifyInvitationGuestsUseCase.notifyGuests(new NotifyInvitationGuestsCommand(
                    affected.invitationIds(), notice.kind(), notice.forGuest(), notice.summary())));
        }
    }
}
