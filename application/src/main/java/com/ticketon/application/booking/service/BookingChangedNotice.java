package com.ticketon.application.booking.service;

import com.ticketon.application.booking.service.ChangeApprovalWriter.CompletedChange;
import com.ticketon.application.notification.port.in.SendNotificationCommand;
import com.ticketon.common.WebAddress;
import com.ticketon.domain.booking.Booking;
import com.ticketon.domain.booking.BookingChange;
import com.ticketon.domain.notification.NotificationContent;
import com.ticketon.domain.notification.NotificationKind;
import com.ticketon.domain.notification.NotificationRecipient;
import com.ticketon.domain.ticket.Ticket;
import java.util.List;

/** 예매 변경 완료 알림 — 새 티켓과, 환불과 결제가 따로 찍힌다는 것을 알린다(docs/12 "관객 대상", docs/08 "관객에게 미리 알려야 합니다"). */
final class BookingChangedNotice {

    private BookingChangedNotice() {
    }

    static SendNotificationCommand of(EventForSale sale, CompletedChange completed, WebAddress webAddress) {
        String eventTitle = BookingNoticeText.eventTitleOf(sale);
        Booking booking = completed.booking();
        BookingChange change = completed.change();
        List<Ticket> newTickets = completed.settlement().tickets();
        return new SendNotificationCommand(NotificationRecipient.audience(booking.audienceAccountId()), NotificationKind.BOOKING_CHANGED,
                new NotificationContent("'%s' 예매를 변경했습니다".formatted(eventTitle), """
                        '%s' 예매를 변경했습니다. 전에 받은 QR과 공유 링크는 더 이상 쓸 수 없습니다.
                        바꾼 티켓: %s
                        새 티켓: %s
                        일시: %s
                        환불 금액: %s
                        새로 결제한 금액: %s
                        예매번호: %s
                        %s새 티켓 보기: %s

                        카드 내역에 환불과 결제가 각각 표시됩니다. 환불은 카드사에 따라 며칠 뒤에 반영될 수 있습니다.
                        """.formatted(eventTitle,
                        BookingNoticeText.placesOf(sale, change.tickets().stream().map(BookingChange.ChangedTicket::replaced).toList()),
                        BookingNoticeText.placesOf(sale, newTickets), BookingNoticeText.datesOf(sale, completed.settlement().booking()),
                        BookingNoticeText.won(change.refundAmount()), BookingNoticeText.won(change.paymentAmount()), booking.number().shown(),
                        ChangedWhilePaying.noticeOf(newTickets, change.tickets().stream().map(BookingChange.ChangedTicket::replaced).toList()),
                        webAddress.page("/tickets/" + newTickets.getFirst().id().orElseThrow()))));
    }
}
