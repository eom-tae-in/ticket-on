package com.ticketon.application.booking.service;

import com.ticketon.application.notification.port.in.SendNotificationCommand;
import com.ticketon.domain.booking.Booking;
import com.ticketon.domain.booking.BookingPaymentFailure;
import com.ticketon.domain.notification.NotificationContent;
import com.ticketon.domain.notification.NotificationKind;
import com.ticketon.domain.notification.NotificationRecipient;

/** 결제 실패 알림 — 돈이 빠져나가지 않았다는 것과 자리가 남아 있는지를 알린다. */
final class PaymentFailedNotice {

    private PaymentFailedNotice() {
    }

    static SendNotificationCommand of(EventForSale sale, Booking booking, BookingPaymentFailure failure, boolean seatsHeld) {
        String eventTitle = BookingNoticeText.eventTitleOf(sale);
        return new SendNotificationCommand(NotificationRecipient.audience(booking.audienceAccountId()), NotificationKind.PAYMENT_FAILED,
                new NotificationContent("'%s' 결제가 되지 않았습니다".formatted(eventTitle), """
                        '%s' 결제가 되지 않아 %s 결제된 금액은 없습니다.
                        사유: %s
                        금액: %s
                        %s
                        """.formatted(eventTitle, booking.replacement().isPresent()
                        ? "예매를 변경하지 못했습니다. 기존 티켓은 그대로입니다." : "예매하지 못했습니다.", failure.message(), BookingNoticeText.won(booking.amount()), seatsHeld
                        ? "좌석은 남은 시간 동안 그대로 잡아 두었습니다. 결제 화면에서 다시 결제할 수 있습니다."
                        : "시간이 지나 좌석이 해제되었습니다. 좌석 선택부터 다시 해 주세요.")));
    }
}
