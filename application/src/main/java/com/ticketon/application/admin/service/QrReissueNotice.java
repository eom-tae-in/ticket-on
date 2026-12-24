package com.ticketon.application.admin.service;

import com.ticketon.application.booking.port.in.QrReissueTicketsResult;
import com.ticketon.application.booking.port.in.QrReissueTicketsResult.ReissuableTicket;
import com.ticketon.application.notification.port.in.SendNotificationCommand;
import com.ticketon.common.WebAddress;
import com.ticketon.domain.notification.NotificationContent;
import com.ticketon.domain.notification.NotificationKind;
import com.ticketon.domain.notification.NotificationRecipient;
import com.ticketon.domain.organizer.RejectionReason;
import com.ticketon.domain.ticket.QrReissueRequest;
import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;

/** 신청한 관객에게 보내는 QR 재발행 완료와 반려(docs/12 "관객 대상"). */
final class QrReissueNotice {

    private QrReissueNotice() {
    }

    /** "새벽의 끝 · 예매 ...0091" — 조작 기록에서 신청을 알아볼 말. */
    static String targetOf(QrReissueTicketsResult booking) {
        return booking.eventTitle() + " · 예매 " + booking.bookingNumber();
    }

    static SendNotificationCommand reissued(QrReissueRequest request, QrReissueTicketsResult booking, WebAddress webAddress) {
        long first = booking.tickets().stream().map(ReissuableTicket::ticketId).filter(request.reissuedTicketIds()::contains).findFirst()
                .orElseThrow();
        return new SendNotificationCommand(NotificationRecipient.audience(request.audienceAccountId()), NotificationKind.QR_REISSUED,
                new NotificationContent("'%s' QR을 새로 발급했습니다".formatted(booking.eventTitle()), """
                        '%s' 티켓의 QR을 새로 발급했습니다.
                        티켓: %s
                        기존 QR과 공유 링크는 더 이상 쓸 수 없습니다. 저장해 둔 QR 캡처도 새로 저장하세요.
                        일행에게 공유한 티켓이 있다면 새 링크를 다시 보내 주세요.

                        새 QR 보기: %s
                        """.formatted(booking.eventTitle(), labelsOf(booking.tickets(), request.reissuedTicketIds()),
                        webAddress.page("/tickets/" + first))));
    }

    static SendNotificationCommand rejected(QrReissueRequest request, QrReissueTicketsResult booking, RejectionReason reason) {
        return new SendNotificationCommand(NotificationRecipient.audience(request.audienceAccountId()), NotificationKind.QR_REISSUE_REJECTED,
                new NotificationContent("'%s' QR 재발행 신청이 반려되었습니다".formatted(booking.eventTitle()), """
                        '%s' 티켓의 QR 재발행 신청이 반려되었습니다. 지금 QR과 공유 링크를 그대로 쓸 수 있습니다.
                        티켓: %s
                        사유: %s
                        """.formatted(booking.eventTitle(), labelsOf(booking.tickets(), request.ticketIds()), reason.text())));
    }

    private static String labelsOf(List<ReissuableTicket> tickets, Collection<Long> ticketIds) {
        return tickets.stream().filter(ticket -> ticketIds.contains(ticket.ticketId())).map(ReissuableTicket::label)
                .collect(Collectors.joining(", "));
    }
}
