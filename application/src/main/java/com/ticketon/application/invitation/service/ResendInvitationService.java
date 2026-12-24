package com.ticketon.application.invitation.service;

import com.ticketon.application.invitation.port.in.ResendInvitationCommand;
import com.ticketon.application.invitation.port.in.ResendInvitationUseCase;
import com.ticketon.application.notification.port.in.SendNotificationUseCase;
import org.springframework.stereotype.Service;

/** 초대권 링크 다시 보내기 — 고른 수단과 연락처를 적어 둔 것이 커밋된 뒤에 보낸다. */
@Service
public class ResendInvitationService implements ResendInvitationUseCase {

    private final InvitationDeliveryChanger deliveryChanger;
    private final SendNotificationUseCase sendNotificationUseCase;

    ResendInvitationService(InvitationDeliveryChanger deliveryChanger, SendNotificationUseCase sendNotificationUseCase) {
        this.deliveryChanger = deliveryChanger;
        this.sendNotificationUseCase = sendNotificationUseCase;
    }

    @Override
    public void resend(ResendInvitationCommand command) {
        sendNotificationUseCase.send(deliveryChanger.change(command));
    }
}
