package com.ticketon.application.booking.service;

import com.ticketon.application.booking.query.DayBeforeReminder;
import com.ticketon.application.notification.port.in.SendNotificationCommand;
import com.ticketon.common.WebAddress;
import com.ticketon.domain.event.Venue;
import com.ticketon.domain.notification.NotificationContent;
import com.ticketon.domain.notification.NotificationKind;
import com.ticketon.domain.notification.NotificationRecipient;
import com.ticketon.domain.ticket.Ticket;
import java.util.List;

/** 공연 전날 리마인더 문자 — 일시, 장소, 좌석, 티켓 링크, QR 저장 안내(docs/10 "QR 미리 저장 안내"). */
final class DayBeforeReminderNotice {

    private DayBeforeReminderNotice() {
    }

    static SendNotificationCommand of(EventForSale sale, DayBeforeReminder reminder, List<Ticket> tickets, WebAddress webAddress) {
        String title = BookingNoticeText.eventTitleOf(sale);
        Venue venue = sale.event().basicInformation().venue();
        return new SendNotificationCommand(NotificationRecipient.audience(reminder.audienceAccountId()), NotificationKind.DAY_BEFORE_REMINDER,
                new NotificationContent("내일은 '%s' 보러 오시는 날입니다".formatted(title), """
                        일시: %s
                        장소: %s (%s)
                        좌석: %s
                        티켓 보기: %s
                        현장에서 인터넷이 불안정할 수 있습니다. QR을 미리 캡처해두면 안심할 수 있어요.
                        """.formatted(BookingNoticeText.dateOf(sale, reminder.sessionId()), venue.name(), venue.address(),
                        BookingNoticeText.placesOf(sale, tickets), webAddress.page("/tickets/" + tickets.getFirst().id().orElseThrow()))));
    }
}
