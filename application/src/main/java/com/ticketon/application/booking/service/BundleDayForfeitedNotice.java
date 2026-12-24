package com.ticketon.application.booking.service;

import com.ticketon.application.booking.service.BundleDayForfeitWriter.ForfeitedDay;
import com.ticketon.application.notification.port.in.SendNotificationCommand;
import com.ticketon.domain.booking.Booking;
import com.ticketon.domain.notification.NotificationContent;
import com.ticketon.domain.notification.NotificationKind;
import com.ticketon.domain.notification.NotificationRecipient;

/** 묶음권 하루 포기 알림 — 환불이 생겼으므로 취소 · 환불 완료로 보낸다(docs/12 "관객 대상"). */
final class BundleDayForfeitedNotice {

    private BundleDayForfeitedNotice() {
    }

    static SendNotificationCommand of(EventForSale sale, Booking booking, ForfeitedDay forfeited) {
        String eventTitle = BookingNoticeText.eventTitleOf(sale);
        String date = BookingNoticeText.dateOf(sale, forfeited.sessionId());
        return new SendNotificationCommand(NotificationRecipient.audience(booking.audienceAccountId()), NotificationKind.CANCELLATION_REFUNDED,
                new NotificationContent("'%s' %s 입장을 포기했습니다".formatted(eventTitle, date), """
                        '%s' %s 입장을 포기했습니다. 그날은 이 티켓으로 들어갈 수 없고, 나머지 날은 그대로 들어갈 수 있습니다.
                        티켓: %s
                        환불 금액: %s
                        배상 금액: %s
                        예매번호: %s

                        환불은 결제하신 수단으로 합니다. 카드사에 따라 며칠 뒤에 반영될 수 있습니다.
                        """.formatted(eventTitle, date, new TicketsOnSale(sale).labelOf(forfeited.ticket()),
                        BookingNoticeText.won(forfeited.amounts().refundAmount()), BookingNoticeText.won(forfeited.amounts().compensation()),
                        booking.number().shown())));
    }
}
