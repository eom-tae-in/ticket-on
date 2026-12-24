package com.ticketon.application.eventchange.service;

import com.ticketon.application.eventchange.service.AffectedTickets.Booker;
import com.ticketon.application.eventchange.service.ChangeNoticeSender.ChangeNotice;
import com.ticketon.common.WebAddress;
import com.ticketon.domain.event.Event;
import com.ticketon.domain.event.EventSchedule;
import com.ticketon.domain.event.SessionTimes;
import com.ticketon.domain.eventchange.ChangeReason;
import com.ticketon.domain.notification.NotificationContent;
import com.ticketon.domain.notification.NotificationKind;
import com.ticketon.domain.ticket.TicketSession;
import java.util.Comparator;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/** 회차 시간 변경 · 연기 · 장소 변경 안내 — 관객은 하실 일이 없고, 못 오시면 공제 없이 취소할 수 있다(docs/04 "공제 면제"). */
@Component
class ScheduleChangeNotices {

    private static final String FOR_GUEST = "\n받으신 초대권으로 그대로 입장하실 수 있습니다.\n";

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
