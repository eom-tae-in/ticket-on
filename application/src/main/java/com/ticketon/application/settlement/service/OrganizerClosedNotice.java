package com.ticketon.application.settlement.service;

import com.ticketon.application.notification.port.in.SendNotificationCommand;
import com.ticketon.domain.account.EmailAddress;
import com.ticketon.domain.notification.ContactPoint;
import com.ticketon.domain.notification.NotificationContent;
import com.ticketon.domain.notification.NotificationKind;
import com.ticketon.domain.notification.NotificationRecipient;
import com.ticketon.domain.organizer.OrganizerName;

/** 주최자가 닫혀 운영진에서 빠졌다는 메일 — 닫은 소유자가 아닌 운영자에게만 보낸다. */
final class OrganizerClosedNotice {

    private OrganizerClosedNotice() {
    }

    static SendNotificationCommand commandFor(OrganizerName organizerName, EmailAddress operatorEmail) {
        return new SendNotificationCommand(NotificationRecipient.contact(ContactPoint.emailOnly(operatorEmail)),
                NotificationKind.REMOVED_FROM_STAFF, new NotificationContent(
                "'%s' 주최자가 닫혔습니다".formatted(organizerName.value()), """
                '%s'의 소유자가 주최자를 닫아 운영진 모두 소속이 끝났습니다.
                이제 이 주최자의 주최 관리에 들어갈 수 없습니다.
                함께한 기간은 운영진 프로필의 참여한 주최자에 남습니다.
                """.formatted(organizerName.value())));
    }
}
