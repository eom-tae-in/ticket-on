package com.ticketon.application.event.service;

import com.ticketon.application.notification.port.in.SendNotificationCommand;
import com.ticketon.common.WebAddress;
import com.ticketon.domain.event.Event;
import com.ticketon.domain.event.NoticeableChange;
import com.ticketon.domain.notification.NotificationContent;
import com.ticketon.domain.notification.NotificationKind;
import com.ticketon.domain.notification.NotificationRecipient;
import java.util.List;
import java.util.stream.Collectors;

/** 행사 정보 변경 알림 — 주최자가 [알리기]를 고르면 예매자에게 보낸다(docs/12 "관객 대상 — 행사 정보 변경"). 소개 글은 길어서 바뀌었다고만 적는다. */
final class EventInformationChangedNotice {

    private EventInformationChangedNotice() {
    }

    static SendNotificationCommand of(Event event, List<NoticeableChange> changes, long audienceAccountId, WebAddress webAddress) {
        String title = event.basicInformation().title().value();
        return new SendNotificationCommand(NotificationRecipient.audience(audienceAccountId), NotificationKind.EVENT_INFORMATION_CHANGED,
                new NotificationContent("'%s' 행사 정보가 바뀌었습니다".formatted(title), """
                        예매하신 '%s'의 행사 정보가 바뀌었습니다.
                        %s

                        행사 페이지: %s
                        """.formatted(title, changes.stream().map(EventInformationChangedNotice::lineOf).collect(Collectors.joining("\n")),
                        webAddress.page("/events/" + event.publicAddress().value()))));
    }

    private static String lineOf(NoticeableChange change) {
        String label = change.target().label();
        return switch (change.target()) {
            case TITLE, BLOCK_NAME -> "%s: %s → %s".formatted(label, change.before(), change.after());
            case INTRODUCTION, POSTER -> "%s: 새 내용으로 바뀜".formatted(label);
        };
    }
}
