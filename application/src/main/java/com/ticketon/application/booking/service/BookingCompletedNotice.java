package com.ticketon.application.booking.service;

import com.ticketon.application.notification.port.in.SendNotificationCommand;
import com.ticketon.common.WebAddress;
import com.ticketon.domain.booking.Booking;
import com.ticketon.domain.notification.NotificationContent;
import com.ticketon.domain.notification.NotificationKind;
import com.ticketon.domain.notification.NotificationRecipient;
import com.ticketon.domain.ticket.Ticket;
import java.util.List;

/** 예매 완료 알림 — 티켓을 바로 저장할 수 있게 티켓 링크와 QR 캡처 안내를 넣는다(docs/12 "관객 대상", docs/10 "QR 미리 저장 안내"). */
final class BookingCompletedNotice {

    private BookingCompletedNotice() {
    }

    static SendNotificationCommand of(EventForSale sale, Booking booking, List<Ticket> tickets, WebAddress webAddress) {
        String eventTitle = BookingNoticeText.eventTitleOf(sale);
        return new SendNotificationCommand(NotificationRecipient.audience(booking.audienceAccountId()), NotificationKind.BOOKING_COMPLETED,
                new NotificationContent("'%s' 예매가 완료되었습니다".formatted(eventTitle), """
                        '%s' 예매가 완료되었습니다.
                        일시: %s
                        좌석: %s
                        예매번호: %s
                        결제 금액: %s

                        %s티켓 보기: %s
                        현장에서 인터넷이 불안정할 수 있습니다. QR을 미리 캡처해두면 안심할 수 있어요.
                        """.formatted(eventTitle, BookingNoticeText.datesOf(sale, booking), BookingNoticeText.placesOf(sale, tickets),
                        booking.number().shown(), BookingNoticeText.won(booking.amount()),
                        ChangedWhilePaying.noticeOf(tickets, List.of()),
                        webAddress.page("/tickets/" + tickets.getFirst().id().orElseThrow()))));
    }
}
