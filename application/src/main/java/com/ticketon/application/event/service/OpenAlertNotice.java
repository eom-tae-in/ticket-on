package com.ticketon.application.event.service;

import com.ticketon.application.event.query.DueOpenAlert;
import com.ticketon.application.notification.port.in.SendNotificationCommand;
import com.ticketon.common.WebAddress;
import com.ticketon.domain.notification.NotificationContent;
import com.ticketon.domain.notification.NotificationKind;
import com.ticketon.domain.notification.NotificationRecipient;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** 오픈 알림 신청자에게 보내는 글 — 예매 오픈, 열리기 전 취소, 삭제. */
final class OpenAlertNotice {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy년 M월 d일(E)", Locale.KOREAN);

    private OpenAlertNotice() {
    }

    static SendNotificationCommand of(DueOpenAlert alert, WebAddress webAddress) {
        return switch (alert.cause()) {
            case OPENED -> command(alert, NotificationKind.BOOKING_OPENED, "'%s' 예매가 열렸습니다".formatted(alert.title()), """
                    기다리시던 '%s' 예매가 열렸습니다.
                    %s장소: %s
                    예매하기: %s
                    """.formatted(alert.title(), alert.firstDate() == null ? "" : "첫 관람일: " + DATE.format(alert.firstDate()) + '\n',
                    alert.venueName(), webAddress.page("/events/" + alert.publicAddress())));
            case CANCELLED -> command(alert, NotificationKind.EVENT_CANCELLED, "'%s' 행사가 취소되었습니다".formatted(alert.title()), """
                    오픈 알림을 신청하신 '%s' 행사가 취소되어 예매가 열리지 않습니다.
                    """.formatted(alert.title()));
            case DELETED -> command(alert, NotificationKind.EVENT_DELETED, "'%s' 행사가 삭제되었습니다".formatted(alert.title()), """
                    오픈 알림을 신청하신 '%s' 행사가 삭제되어 예매가 열리지 않습니다.
                    """.formatted(alert.title()));
        };
    }

    private static SendNotificationCommand command(DueOpenAlert alert, NotificationKind kind, String title, String body) {
        return new SendNotificationCommand(NotificationRecipient.audience(alert.audienceAccountId()), kind,
                new NotificationContent(title, body));
    }
}
