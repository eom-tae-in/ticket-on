package com.ticketon.domain.checkin;

import com.ticketon.common.KoreanTime;
import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.event.Event;
import com.ticketon.domain.event.EventSchedule;
import com.ticketon.domain.event.EventSession;
import com.ticketon.domain.event.SessionTimes;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * 한 행사의 검표 시간 — 검표가 언제 닫히고, 지금 어느 회차를 검표할 때인지.
 * <p>
 * 회차형은 종료 시각을 비워 둘 수 있다(docs/02 "회차의 시간 정보"). 그러면 <b>그날이 끝날 때까지</b> 검표를 받는다 — 공연 중에 늦게 온 관객을 막지 않고,
 * 다음 날 회차와도 섞이지 않는다.
 */
public final class CheckinHours {

    private final Event event;
    private final EventSchedule schedule;

    public CheckinHours(Event event, EventSchedule schedule) {
        this.event = event;
        this.schedule = schedule;
    }

    /** 마지막 회차가 끝났으면 검표 계정이 잠기고 검표 화면이 닫힌다(docs/01 "검표 계정 — 수명"). */
    public void requireOpen(Instant now) {
        boolean lastSessionEnded = schedule.lastSession()
                .map(session -> !now.isBefore(endOf(schedule.timesOf(session))))
                .orElse(false);
        if (event.status().isFinished() || lastSessionEnded) {
            throw new RuleViolationException(CheckinErrorCode.CHECKIN_CLOSED, "행사 " + schedule.eventId());
        }
    }

    /** 오늘(한국 날짜) 취소되지 않은 회차가 있는지 — 비밀번호를 재발급하기 전에 경고한다. */
    public boolean hasSessionToday(Instant now) {
        LocalDate today = KoreanTime.toDate(now);
        return liveSessions().stream().anyMatch(session -> schedule.timesOf(session).date().equals(today));
    }

    /** 검표 화면 머리에 보일 회차 — 아직 검표가 끝나지 않은 회차 중 가장 이른 것. 모두 끝났거나 회차가 없으면 비어 있다. */
    public Optional<EventSession> currentSession(Instant now) {
        return liveSessions().stream().filter(session -> now.isBefore(closesAt(schedule.timesOf(session)))).findFirst();
    }

    /** 그 회차의 검표가 열리는 시각. */
    public Instant opensAt(SessionTimes times) {
        return times.checkinOpensAt(event.bookingSettings());
    }

    /** 그 회차의 검표가 닫히는 시각 — 회차형은 종료 시각, 종일형은 마지막 입장. */
    public static Instant closesAt(SessionTimes times) {
        return times.checkinClosesAt().orElseGet(() -> KoreanTime.endOfDay(times.date()));
    }

    private static Instant endOf(SessionTimes times) {
        return times.endsAt().orElseGet(() -> KoreanTime.endOfDay(times.date()));
    }

    private List<EventSession> liveSessions() {
        return schedule.sessions().stream()
                .filter(session -> !session.isCancelled())
                .sorted(Comparator.comparing(session -> schedule.timesOf(session).startsAt()))
                .toList();
    }
}
