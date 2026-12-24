package com.ticketon.application.eventchange.service;

import com.ticketon.application.notification.port.in.SendNotificationCommand;
import com.ticketon.domain.booking.Booking;
import com.ticketon.domain.event.Event;
import com.ticketon.domain.event.EventSchedule;
import com.ticketon.domain.eventchange.CompensationDecision;
import com.ticketon.domain.eventchange.HeldCompensation;
import com.ticketon.domain.eventchange.OrganizerCancellation;
import com.ticketon.domain.notification.NotificationContent;
import com.ticketon.domain.notification.NotificationKind;
import com.ticketon.domain.notification.NotificationRecipient;
import com.ticketon.domain.pricing.Money;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** 불가항력 확인 결과를 알리는 글 — 관객에게는 한 사람에 하나, 주최자에게 하나(docs/12). */
final class HeldCompensationNotices {

    private final Event event;
    private final EventSchedule schedule;
    private final OrganizerCancellation cancellation;

    HeldCompensationNotices(Event event, EventSchedule schedule, OrganizerCancellation cancellation) {
        this.event = event;
        this.schedule = schedule;
        this.cancellation = cancellation;
    }

    /** "여름밤 페스티벌 · 8월 29일(토) 회차 취소". */
    String target() {
        return title() + " · " + EventChangeText.cancellationOf(schedule, cancellation.reason(), Set.copyOf(cancellation.sessionIds()));
    }

    List<SendNotificationCommand> toBookers(List<Booking> bookings) {
        Map<Long, List<Booking>> byAudience = bookings.stream()
                .collect(Collectors.groupingBy(Booking::audienceAccountId, LinkedHashMap::new, Collectors.toList()));
        return byAudience.entrySet().stream().map(booker -> toBooker(booker.getKey(), booker.getValue())).toList();
    }

    private SendNotificationCommand toBooker(long audienceAccountId, List<Booking> bookings) {
        StringBuilder text = new StringBuilder("%s의 배상 여부를 확인했습니다.\n".formatted(what()));
        if (isPaid()) {
            text.append("불가항력으로 볼 수 없어 배상해 드립니다.\n배상 금액: ").append(EventChangeText.won(amountOf(bookings))).append('\n');
        } else {
            text.append("천재지변이나 정부의 공연 금지처럼 주최자가 막을 수 없는 사유로 확인되어 배상은 없습니다. 티켓 금액은 이미 환불해 드렸습니다.\n");
        }
        text.append("예매번호: ").append(bookings.stream().map(booking -> booking.number().shown()).collect(Collectors.joining(", "))).append('\n');
        return new SendNotificationCommand(NotificationRecipient.audience(audienceAccountId), NotificationKind.FORCE_MAJEURE_COMPENSATION_DECIDED,
                new NotificationContent("'%s' 취소 배상 확인 결과를 알려드립니다".formatted(title()), text.toString()));
    }

    SendNotificationCommand toOrganizer() {
        String result = isPaid()
                ? "불가항력으로 볼 수 없어 예매자에게 배상합니다. 배상 금액은 정산에서 뺍니다.\n배상 합계: "
                : "불가항력으로 인정되어 배상이 면제되었습니다.\n면제된 배상: ";
        return new SendNotificationCommand(NotificationRecipient.organizer(event.organizerId()), NotificationKind.FORCE_MAJEURE_REVIEW_DECIDED,
                new NotificationContent("'%s' 불가항력 확인 결과 — 배상 %s".formatted(title(), isPaid() ? "지급" : "면제"),
                        "%s의 불가항력 여부를 관리자가 확인했습니다.\n%s%s\n".formatted(what(), result, EventChangeText.won(cancellation.heldTotal()))));
    }

    private String what() {
        return "'%s' %s".formatted(title(), EventChangeText.cancellationOf(schedule, cancellation.reason(), Set.copyOf(cancellation.sessionIds())));
    }

    private Money amountOf(List<Booking> bookings) {
        Set<Long> bookingIds = bookings.stream().map(booking -> booking.id().orElseThrow()).collect(Collectors.toSet());
        return Money.sum(cancellation.heldCompensations().stream().filter(held -> bookingIds.contains(held.bookingId()))
                .map(HeldCompensation::amount).toList());
    }

    private boolean isPaid() {
        return cancellation.decision() == CompensationDecision.PAID;
    }

    private String title() {
        return event.basicInformation().title().value();
    }
}
