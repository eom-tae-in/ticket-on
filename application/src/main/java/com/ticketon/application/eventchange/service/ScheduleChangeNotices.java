package com.ticketon.application.eventchange.service;

import com.ticketon.application.eventchange.service.AffectedTickets.Affected;
import com.ticketon.application.eventchange.service.AffectedTickets.Booker;
import com.ticketon.application.eventchange.service.ChangeNoticeSender.ChangeNotice;
import com.ticketon.application.notification.port.in.SendNotificationCommand;
import com.ticketon.common.WebAddress;
import com.ticketon.domain.event.Event;
import com.ticketon.domain.event.EventSchedule;
import com.ticketon.domain.event.SessionTimes;
import com.ticketon.domain.eventchange.ChangeReason;
import com.ticketon.domain.eventchange.EventChangeRequest;
import com.ticketon.domain.eventchange.VenueMove;
import com.ticketon.domain.notification.NotificationContent;
import com.ticketon.domain.notification.NotificationKind;
import com.ticketon.domain.notification.NotificationRecipient;
import com.ticketon.domain.organizer.RejectionReason;
import com.ticketon.domain.ticket.TicketSession;
import java.util.Comparator;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/** 회차 시간 변경 · 연기 · 장소 변경 안내 — 관객은 하실 일이 없고, 못 오시면 공제 없이 취소할 수 있다(docs/04 "공제 면제"). */
@Component
class ScheduleChangeNotices {

    private static final String FOR_GUEST = "\n받으신 초대권으로 그대로 입장하실 수 있습니다.\n";

    private static final String FOR_MOVED_GUEST = "\n좌석 배치가 달라 좌석이 바뀌었을 수 있습니다. 새 좌석은 받으신 초대권 링크에서 확인해 주세요. 초대권은 그대로 쓰실 수 있습니다.\n";

    private final WebAddress webAddress;

    ScheduleChangeNotices(WebAddress webAddress) {
        this.webAddress = webAddress;
    }

    /**
     * 회차 시간 변경 또는 연기.
     *
     * @param schedule 바뀐 뒤의 일정
     * @param before   바뀐 회차마다 바뀌기 전의 시각
     * @param reason   관객에게 전할 사유. 없으면 null
     */
    ChangeNotice timesChanged(NotificationKind kind, Event event, EventSchedule schedule, Map<Long, SessionTimes> before, ChangeReason reason) {
        boolean postponed = kind == NotificationKind.SESSION_POSTPONED;
        String title = event.basicInformation().title().value();
        String subject = postponed ? "'%s' 공연이 연기되었습니다".formatted(title) : "'%s' 회차 시간이 바뀌었습니다".formatted(title);
        String opening = postponed ? "'%s' 회차가 다른 날짜로 연기되었습니다.\n".formatted(title) : "'%s' 회차 시간이 바뀌었습니다.\n".formatted(title);
        String because = reasonLine(reason);
        return new ChangeNotice(kind,
                booker -> new NotificationContent(subject, opening + movesOf(schedule, before, sessionIdsOf(booker)) + because
                        + "\n좌석과 QR은 그대로입니다. 바뀐 일정에 오실 수 있으면 하실 일이 없습니다.\n" + cancelLine(event, "바뀐 일정에 오시기 어려우면")),
                new NotificationContent(subject, opening + movesOf(schedule, before, before.keySet()) + because + FOR_GUEST),
                postponed ? "회차 연기" : "회차 시간 변경");
    }

    /**
     * 관리자가 승인한 연기 · 장소 변경. 장소와 일시가 함께 바뀌어도 한 번에 알린다.
     *
     * @param movedSeats 새 배치도로 옮긴 티켓마다 "R석 1열 1번 → R석 2열 3번". 배치가 그대로면 비어 있다
     */
    ChangeNotice approved(Event event, EventSchedule schedule, Map<Long, SessionTimes> before, EventChangeRequest request,
            Map<Long, String> movedSeats) {
        return request.venueMove()
                .map(venue -> venueChanged(event, schedule, before, venue, request.newFloorPlan().isPresent(), movedSeats, request.reason()))
                .orElseGet(() -> timesChanged(NotificationKind.SESSION_POSTPONED, event, schedule, before, request.reason()));
    }

    private ChangeNotice venueChanged(Event event, EventSchedule schedule, Map<Long, SessionTimes> before, VenueMove move,
            boolean newFloorPlan, Map<Long, String> movedSeats, ChangeReason reason) {
        String title = event.basicInformation().title().value();
        String subject = "'%s' 장소가 바뀌었습니다".formatted(title);
        String opening = "'%s' 장소가 바뀌었습니다.\n바뀌기 전: %s\n바뀐 장소: %s\n주소: %s\n%s".formatted(title, move.before().name(),
                move.after().name(), move.after().address(), move.venueDetails() == null ? "" : "안내: " + move.venueDetails() + '\n');
        String because = reasonLine(reason);
        return new ChangeNotice(NotificationKind.VENUE_CHANGED,
                booker -> new NotificationContent(subject, opening + timesToo(schedule, before, sessionIdsOf(booker)) + because
                        + seatLines(booker, movedSeats) + "새 장소로 오실 수 있으면 하실 일이 없습니다.\n" + cancelLine(event, "새 장소로 오시기 어려우면")),
                new NotificationContent(subject, opening + timesToo(schedule, before, before.keySet()) + because
                        + (newFloorPlan ? FOR_MOVED_GUEST : FOR_GUEST)), "장소 변경");
    }

    private static String seatLines(Booker booker, Map<Long, String> movedSeats) {
        String lines = booker.tickets().stream().map(ticket -> movedSeats.get(ticket.id().orElseThrow())).filter(Objects::nonNull)
                .map(line -> line + '\n').collect(Collectors.joining());
        return lines.isEmpty() ? "\n좌석과 QR은 그대로입니다. "
                : "\n좌석 배치가 달라 같은 구역의 새 좌석으로 옮겼습니다.\n" + lines + "QR은 그대로입니다. ";
    }

    private static String timesToo(EventSchedule schedule, Map<Long, SessionTimes> before, Set<Long> sessionIds) {
        String moves = movesOf(schedule, before, sessionIds);
        return moves.isEmpty() ? "" : "\n일시도 함께 바뀌었습니다.\n" + moves;
    }

    SendNotificationCommand approvedToOrganizer(Event event, EventChangeRequest request, Affected affected) {
        String title = event.basicInformation().title().value();
        return toOrganizer(event, NotificationKind.VENUE_SCHEDULE_CHANGE_APPROVED, "'%s' %s이 승인되었습니다".formatted(title, changeWord(request)), """
                '%s'에 신청하신 변경을 관리자가 승인했습니다.
                %s
                예매자 %d명에게 메일과 문자를 보냅니다. 이미 산 표는 공제 없이 취소할 수 있습니다.
                %s""".formatted(title, changeOf(request), affected.bookers().size(), request.newFloorPlan().isEmpty() ? ""
                : "새 배치도에는 판매 제외 좌석이 옮겨지지 않았습니다. 관계자석이 필요하면 초대권 화면에서 다시 정해 주세요.\n"));
    }

    SendNotificationCommand rejectedToOrganizer(Event event, EventChangeRequest request, RejectionReason reason) {
        String title = event.basicInformation().title().value();
        return toOrganizer(event, NotificationKind.VENUE_SCHEDULE_CHANGE_REJECTED, "'%s' %s이 반려되었습니다".formatted(title, changeWord(request)), """
                '%s'에 신청하신 변경이 반려되었습니다. 일정과 장소는 그대로입니다.
                %s
                반려 사유: %s
                """.formatted(title, changeOf(request), reason.text()));
    }

    private static SendNotificationCommand toOrganizer(Event event, NotificationKind kind, String subject, String body) {
        return new SendNotificationCommand(NotificationRecipient.organizer(event.organizerId()), kind, new NotificationContent(subject, body));
    }

    private static String changeWord(EventChangeRequest request) {
        return request.kind().label() + " 신청";
    }

    private static String changeOf(EventChangeRequest request) {
        return EventChangeText.changeOf(request.venueMove().orElse(null), request.sessionMoves());
    }

    private String cancelLine(Event event, String when) {
        return when + " 공제 없이 취소하실 수 있습니다.\n취소하기: "
                + webAddress.page("/tickets/events/" + event.publicAddress().value() + "/cancel") + '\n';
    }

    private static String reasonLine(ChangeReason reason) {
        return reason == null ? "" : "사유: " + reason.value() + '\n';
    }

    private static Set<Long> sessionIdsOf(Booker booker) {
        return booker.tickets().stream().flatMap(ticket -> ticket.sessions().stream()).filter(session -> !session.isForfeited())
                .map(TicketSession::sessionId).collect(Collectors.toSet());
    }

    /** 가진 표의 회차만 이른 순으로 쓴다. */
    private static String movesOf(EventSchedule schedule, Map<Long, SessionTimes> before, Set<Long> sessionIds) {
        return before.entrySet().stream().filter(entry -> sessionIds.contains(entry.getKey()))
                .sorted(Comparator.comparing(entry -> entry.getValue().startsAt()))
                .map(entry -> "바뀌기 전: %s\n바뀐 뒤: %s\n".formatted(EventChangeText.timesOf(entry.getValue()),
                        EventChangeText.timesOf(schedule.timesOf(schedule.session(entry.getKey())))))
                .collect(Collectors.joining());
    }
}
