package com.ticketon.application.booking.service;

import com.ticketon.application.booking.service.TicketCancellationWriter.CancelledTickets;
import com.ticketon.application.notification.port.in.SendNotificationCommand;
import com.ticketon.domain.notification.NotificationContent;
import com.ticketon.domain.notification.NotificationKind;
import com.ticketon.domain.notification.NotificationRecipient;

/** 취소 · 환불 완료 알림 — 예매 건마다 하나다(docs/12 "관객 대상"). 환불도 예매 건마다 따로 들어온다. */
final class TicketsCancelledNotice {

    private TicketsCancelledNotice() {
    }

    static SendNotificationCommand of(EventForSale sale, CancelledTickets cancelled) {
        String eventTitle = BookingNoticeText.eventTitleOf(sale);
        return new SendNotificationCommand(NotificationRecipient.audience(cancelled.booking().audienceAccountId()),
                NotificationKind.CANCELLATION_REFUNDED,
                new NotificationContent("'%s' 예매를 취소했습니다".formatted(eventTitle), """
                        '%s' 예매를 취소했습니다. 취소한 티켓의 QR은 더 이상 쓸 수 없습니다.
                        취소한 티켓: %s
                        환불 금액: %s%s
                        예매번호: %s

                        결제하신 수단으로 환불합니다. 카드사에 따라 며칠 뒤에 반영될 수 있습니다.
                        """.formatted(eventTitle, BookingNoticeText.placesOf(sale, cancelled.tickets()),
                        BookingNoticeText.won(cancelled.refundAmount()), compensationOf(cancelled), cancelled.booking().number().shown())));
    }

    /** 출연자가 바뀐 표를 취소했을 때만 한 줄 더 있다. */
    private static String compensationOf(CancelledTickets cancelled) {
        return cancelled.compensation().isZero() ? "" : "\n배상 금액: " + BookingNoticeText.won(cancelled.compensation());
    }
}
