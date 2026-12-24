package com.ticketon.application.invitation.service;

import com.ticketon.application.invitation.port.in.NotifyInvitationGuestsCommand;
import com.ticketon.application.invitation.port.in.NotifyInvitationGuestsUseCase;
import com.ticketon.application.invitation.port.out.DirectInvitationNoticeRepository;
import com.ticketon.application.invitation.port.out.InvitationRepository;
import com.ticketon.application.notification.port.in.SendNotificationCommand;
import com.ticketon.application.notification.port.in.SendNotificationUseCase;
import com.ticketon.domain.invitation.DirectInvitationNotice;
import com.ticketon.domain.invitation.Invitation;
import com.ticketon.domain.notification.ContactPoint;
import com.ticketon.domain.notification.NotificationRecipient;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;

/** 초대권 받는 사람에게 알리기 — 발권할 때(또는 다시 보낼 때) 고른 수단으로 보내고, 보낼 수단이 없으면 주최자에게 남긴다. */
@Service
public class NotifyInvitationGuestsService implements NotifyInvitationGuestsUseCase {

    private final InvitationRepository invitationRepository;
    private final DirectInvitationNoticeRepository noticeRepository;
    private final SendNotificationUseCase sendNotificationUseCase;
    private final Clock clock;

    NotifyInvitationGuestsService(InvitationRepository invitationRepository, DirectInvitationNoticeRepository noticeRepository,
            SendNotificationUseCase sendNotificationUseCase, Clock clock) {
        this.invitationRepository = invitationRepository;
        this.noticeRepository = noticeRepository;
        this.sendNotificationUseCase = sendNotificationUseCase;
        this.clock = clock;
    }

    @Override
    public void notifyGuests(NotifyInvitationGuestsCommand command) {
        Instant now = clock.instant();
        List<DirectInvitationNotice> direct = new ArrayList<>();
        List<ContactPoint> reachable = new ArrayList<>();
        for (Invitation invitation : invitationRepository.findByIds(command.invitationIds())) {
            Optional<ContactPoint> contact = invitation.deliveryContact();
            if (contact.isPresent()) {
                reachable.add(contact.get());
            } else {
                direct.add(DirectInvitationNotice.of(invitation.id().orElseThrow(), command.summary(), now));
            }
        }
        noticeRepository.addAll(direct);
        reachable.forEach(contact -> sendNotificationUseCase.send(
                new SendNotificationCommand(NotificationRecipient.contact(contact), command.kind(), command.content())));
    }
}
