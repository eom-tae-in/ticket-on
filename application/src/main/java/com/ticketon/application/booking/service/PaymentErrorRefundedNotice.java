package com.ticketon.application.booking.service;

import com.ticketon.application.notification.port.in.SendNotificationCommand;
import com.ticketon.domain.booking.Booking;
import com.ticketon.domain.notification.NotificationContent;
import com.ticketon.domain.notification.NotificationKind;
import com.ticketon.domain.notification.NotificationRecipient;

/** 결제 오류 환불 알림 — 사과하고 전액을 돌려줬다고 알린다(docs/06 "자동 환불 + 사과 안내"). */
final class PaymentErrorRefundedNotice {

    private PaymentErrorRefundedNotice() {
    }

    static SendNotificationCommand of(EventForSale sale, Booking booking) {
        String eventTitle = BookingNoticeText.eventTitleOf(sale);
        return new SendNotificationCommand(NotificationRecipient.audience(booking.audienceAccountId()), NotificationKind.CANCELLATION_REFUNDED,
                new NotificationContent("'%s' %s 완료하지 못해 전액 환불했습니다".formatted(eventTitle, booking.replacement().isPresent() ? "예매 변경을" : "예매를"), """
                        죄송합니다. '%s' 결제는 승인되었지만 저희 쪽 오류로 좌석을 확정하지 못했습니다.
                        결제한 %s은 전액 환불했습니다. 카드사에 따라 며칠 뒤에 반영될 수 있습니다.
                        %s
                        """.formatted(eventTitle, BookingNoticeText.won(booking.amount()), booking.replacement().isPresent()
                        ? "기존 티켓은 그대로 쓰실 수 있습니다." : "예매번호: " + booking.number().shown())));
    }
}
