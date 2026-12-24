package com.ticketon.application.invitation.service;

import com.ticketon.application.notification.port.in.SendNotificationCommand;
import com.ticketon.common.WebAddress;
import com.ticketon.domain.event.EventSchedule;
import com.ticketon.domain.invitation.Invitation;
import com.ticketon.domain.invitation.InvitationKind;
import com.ticketon.domain.invitation.InvitationLinkKey;
import com.ticketon.domain.notification.NotificationContent;
import com.ticketon.domain.notification.NotificationKind;
import com.ticketon.domain.notification.NotificationRecipient;
import com.ticketon.domain.ticket.Ticket;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Collectors;

/** 초대권 링크를 전하는 문자 · 이메일(docs/09 "전달 수단"). 발권할 때와 다시 보낼 때 같은 글이다. */
final class InvitationNotice {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy년 M월 d일(E)", Locale.KOREAN);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    private InvitationNotice() {
    }

    /**
     * @param tickets 살아 있는 티켓 — 하나 이상
     * @return 링크 복사로 전하는 초대권이면 비어 있다
     */
    static Optional<SendNotificationCommand> of(InvitationEvent target, Invitation invitation, List<Ticket> tickets, WebAddress webAddress) {
        return invitation.deliveryContact().map(contact -> {
            String eventTitle = target.event().basicInformation().title().value();
            String share = invitation.kind() == InvitationKind.GROUP
                    ? "링크에서 %d장을 한 장씩 나눠 보낼 수 있습니다.".formatted(tickets.size()) : "이 링크를 다른 사람에게 보내지 마세요.";
            return new SendNotificationCommand(NotificationRecipient.contact(contact), NotificationKind.INVITATION_DELIVERED,
                    new NotificationContent("'%s' 초대권이 도착했습니다".formatted(eventTitle), """
                            '%s'에 초대합니다.
                            받는 분: %s
                            일시: %s
                            장소: %s

                            초대권 보기: %s
                            입구에서 이 화면의 QR을 보여 주세요. %s
                            """.formatted(eventTitle, invitation.recipient(), datesOf(target.schedule(), tickets.getFirst()),
                            target.event().basicInformation().venue().name(), linkOf(invitation.linkKey(), webAddress), share)));
        });
    }

    static String linkOf(InvitationLinkKey linkKey, WebAddress webAddress) {
        return webAddress.page("/i/" + linkKey.value());
    }

    private static String datesOf(EventSchedule schedule, Ticket ticket) {
        return ticket.sessionIds().stream()
                .map(sessionId -> DATE.format(schedule.dateOf(sessionId).date())
                        + schedule.session(sessionId).time().map(time -> " " + TIME.format(time.startTime())).orElse(""))
                .collect(Collectors.joining(", "));
    }
}
