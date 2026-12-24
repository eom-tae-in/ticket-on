package com.ticketon.application.admin.service;

import com.ticketon.application.notification.port.in.SendNotificationCommand;
import com.ticketon.domain.account.EmailAddress;
import com.ticketon.domain.notification.ContactPoint;
import com.ticketon.domain.notification.NotificationContent;
import com.ticketon.domain.notification.NotificationKind;
import com.ticketon.domain.notification.NotificationRecipient;
import com.ticketon.domain.organizer.OrganizerName;
import com.ticketon.domain.organizer.RejectionReason;

/** 다시 열기 승인 / 반려 메일 — 신청서의 이메일로 보낸다(docs/12 "주최자 대상"). */
final class ReopeningDecidedNotice {

    private ReopeningDecidedNotice() {
    }

    static SendNotificationCommand approved(EmailAddress addressee, OrganizerName organizerName) {
        return commandFor(addressee, NotificationKind.REOPEN_APPROVED, "'%s' 주최자를 다시 열었습니다".formatted(organizerName.value()),
                """
                '%s'의 다시 열기 신청이 승인되었습니다.
                신청하신 분이 소유자이고, 지난 행사와 이력이 그대로 이어집니다.
                함께하던 운영자는 다시 초대해 주세요.
                """.formatted(organizerName.value()));
    }

    static SendNotificationCommand rejected(EmailAddress addressee, OrganizerName organizerName, RejectionReason reason) {
        return commandFor(addressee, NotificationKind.REOPEN_REJECTED,
                "'%s' 다시 열기 신청이 반려되었습니다".formatted(organizerName.value()), """
                '%s'의 다시 열기 신청이 반려되었습니다. 주최자는 닫힌 채로 있습니다.

                반려 사유: %s

                내용을 보완해 언제든 다시 신청할 수 있습니다.
                """.formatted(organizerName.value(), reason.text()));
    }

    private static SendNotificationCommand commandFor(EmailAddress addressee, NotificationKind kind, String title, String body) {
        return new SendNotificationCommand(NotificationRecipient.contact(ContactPoint.emailOnly(addressee)), kind,
                new NotificationContent(title, body));
    }
}
