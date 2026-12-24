package com.ticketon.application.eventchange.service;

import com.ticketon.application.booking.service.RefundSender;
import com.ticketon.application.eventchange.service.SessionCancellationExecutor.Executed;
import com.ticketon.application.invitation.port.in.NotifyInvitationGuestsUseCase;
import com.ticketon.application.notification.port.in.SendNotificationUseCase;
import com.ticketon.common.WebAddress;
import org.springframework.stereotype.Component;

/** 취소를 저장한 뒤 이어서 하는 일 — 결제 업체에 환불을 요청하고, 관객과 초대권 받은 사람에게 알린다. 환불이 늦어도 알림은 기다리지 않는다. */
@Component
class CancellationFollowUp {

    private final AfterCommitExecution afterCommitExecution;
    private final RefundSender refundSender;
    private final SendNotificationUseCase sendNotificationUseCase;
    private final NotifyInvitationGuestsUseCase notifyInvitationGuestsUseCase;
    private final WebAddress webAddress;

    CancellationFollowUp(AfterCommitExecution afterCommitExecution, RefundSender refundSender, SendNotificationUseCase sendNotificationUseCase,
            NotifyInvitationGuestsUseCase notifyInvitationGuestsUseCase, WebAddress webAddress) {
        this.afterCommitExecution = afterCommitExecution;
        this.refundSender = refundSender;
        this.sendNotificationUseCase = sendNotificationUseCase;
        this.notifyInvitationGuestsUseCase = notifyInvitationGuestsUseCase;
        this.webAddress = webAddress;
    }

    void start(Executed executed) {
        String task = executed.cancellation().reason().label() + " · 행사 " + executed.schedule().eventId();
        CancellationNotices notices = new CancellationNotices(executed, webAddress);
        afterCommitExecution.run(task + " 환불", () -> AfterCommitExecution.forEach(task + " 환불",
                executed.bookings().stream().flatMap(booking -> booking.refunds().stream()).toList(), refundSender::send));
        afterCommitExecution.run(task + " 알림", () -> AfterCommitExecution.forEach(task + " 알림", executed.bookings(),
                booking -> sendNotificationUseCase.send(notices.toBooker(booking))));
        if (!executed.invitationIds().isEmpty()) {
            afterCommitExecution.run(task + " 초대권 알림", () -> notifyInvitationGuestsUseCase.notifyGuests(notices.toInvitationGuests()));
        }
    }
}
