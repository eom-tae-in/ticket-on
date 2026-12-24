package com.ticketon.application.eventchange.service;

import com.ticketon.application.eventchange.service.SessionCancellationExecutor.Executed;
import com.ticketon.application.eventchange.service.SessionCancellationExecutor.SettledBooking;
import com.ticketon.application.invitation.port.in.NotifyInvitationGuestsCommand;
import com.ticketon.application.notification.port.in.SendNotificationCommand;
import com.ticketon.common.WebAddress;
import com.ticketon.domain.event.EventStatus;
import com.ticketon.domain.eventchange.BookingSettlement;
import com.ticketon.domain.notification.NotificationContent;
import com.ticketon.domain.notification.NotificationKind;
import com.ticketon.domain.notification.NotificationRecipient;
import java.util.List;
import java.util.Set;

/**
 * 회차 취소 · 행사 취소 · 공연 중단 알림의 글(docs/12 "관객 대상"). 예매 건마다 하나다 — 환불도 예매 건마다 따로 들어온다. 배상은 불가항력이면 "배상 여부는
 * 확인 후 알려드립니다"로 알린다.
 */
final class CancellationNotices {

    private final Executed executed;
    private final WebAddress webAddress;

    CancellationNotices(Executed executed, WebAddress webAddress) {
        this.executed = executed;
        this.webAddress = webAddress;
    }

    SendNotificationCommand toBooker(SettledBooking booking) {
        BookingSettlement settlement = booking.settlement();
        StringBuilder text = new StringBuilder(opening()).append('\n');
        if (!settlement.cancelledTickets().isEmpty()) {
            text.append("취소된 티켓: %d매. QR은 더 이상 쓸 수 없습니다.\n".formatted(settlement.cancelledTickets().size()));
        }
        if (!settlement.keptBundles().isEmpty()) {
            text.append("묶음권 %d매: 그날 몫만 환불하고 티켓은 그대로 유효합니다. 남은 날에는 그대로 입장하실 수 있습니다.\n"
                    .formatted(settlement.keptBundles().size()));
        }
        text.append("환불 금액: ").append(EventChangeText.won(settlement.refundTotal())).append('\n');
        if (settlement.held()) {
            text.append("배상 여부는 확인 후 알려드립니다.\n");
        } else if (!settlement.compensationTotal().isZero()) {
            text.append("배상 금액: ").append(EventChangeText.won(settlement.compensationTotal())).append('\n');
        }
        text.append("예매번호: ").append(booking.booking().number().shown()).append("\n\n")
                .append("결제하신 수단으로 환불합니다. 카드사에 따라 며칠 뒤에 반영될 수 있습니다.\n");
        if (offersOtherSessions()) {
            text.append("\n다른 회차 예매하기: ").append(webAddress.page("/events/" + executed.event().publicAddress().value())).append('\n');
        }
        return new SendNotificationCommand(NotificationRecipient.audience(booking.booking().audienceAccountId()), kind(),
                new NotificationContent(subject(), text.toString()));
    }

    NotifyInvitationGuestsCommand toInvitationGuests() {
        return new NotifyInvitationGuestsCommand(executed.invitationIds(), kind(), new NotificationContent(subject(), opening()
                + "\n받으신 초대권으로는 이 날 입장하실 수 없습니다. 여러 날 쓰는 초대권이라면 남은 날은 그대로 쓰실 수 있습니다.\n"), summary());
    }

    NotificationKind kind() {
        return switch (executed.cancellation().reason()) {
            case SESSION_CANCELLED -> NotificationKind.SESSION_CANCELLED;
            case EVENT_CANCELLED -> NotificationKind.EVENT_CANCELLED;
            case PERFORMANCE_STOPPED -> NotificationKind.PERFORMANCE_INTERRUPTED;
            default -> throw new IllegalStateException("회차 단위 취소가 아닙니다: " + executed.cancellation().reason());
        };
    }

    private String subject() {
        return switch (kind()) {
            case EVENT_CANCELLED -> "'%s' 행사가 취소되었습니다".formatted(title());
            case PERFORMANCE_INTERRUPTED -> "'%s' 공연 중단으로 환불해 드립니다".formatted(title());
            default -> "'%s' %s 회차가 취소되었습니다".formatted(title(), EventChangeText.shortDateOf(executed.schedule(), onlySession()));
        };
    }

    private String opening() {
        String dates = EventChangeText.datesOf(executed.schedule(), sessionIds());
        return switch (kind()) {
            case EVENT_CANCELLED -> "'%s' 행사가 취소되었습니다. 취소된 회차: %s".formatted(title(), dates);
            case PERFORMANCE_INTERRUPTED -> "'%s' %s 공연이 도중에 중단되어 전액 환불해 드립니다.".formatted(title(), dates);
            default -> "'%s' %s 회차가 취소되었습니다.".formatted(title(), dates);
        };
    }

    /** 주최자의 "직접 알려야 할 초대권"에 띄울 한 줄. */
    private String summary() {
        return EventChangeText.cancellationOf(executed.schedule(), executed.cancellation().reason(), sessionIds());
    }

    private boolean offersOtherSessions() {
        return kind() == NotificationKind.SESSION_CANCELLED
                && Set.of(EventStatus.ON_SALE, EventStatus.SALES_PAUSED).contains(executed.event().status());
    }

    private String title() {
        return executed.event().basicInformation().title().value();
    }

    private Set<Long> sessionIds() {
        return executed.cancellation().sessionIds();
    }

    private long onlySession() {
        return List.copyOf(sessionIds()).getFirst();
    }
}
