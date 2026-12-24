package com.ticketon.domain.eventchange;

import com.ticketon.domain.event.EventSchedule;
import java.time.Instant;
import java.time.LocalTime;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** 한 번에 옮기는 회차들. 한 주씩 미루면 앞 회차가 뒤 회차의 자리로 가므로, 비켜 줄 회차부터 옮긴다. */
public record SessionMoves(List<SessionMove> values) {

    private static final Comparator<SessionMove.DateAndTime> CHRONOLOGICAL = Comparator.comparing(SessionMove.DateAndTime::date)
            .thenComparing(SessionMove.DateAndTime::startTime, Comparator.nullsFirst(Comparator.<LocalTime>naturalOrder()));

    public SessionMoves {
        values = values.stream().sorted(Comparator.comparing(SessionMove::before, CHRONOLOGICAL)).toList();
        if (values.stream().map(SessionMove::sessionId).distinct().count() != values.size()) {
            throw new IllegalArgumentException("같은 회차를 두 번 옮길 수 없습니다: " + values);
        }
    }

    public static SessionMoves none() {
        return new SessionMoves(List.of());
    }

    public boolean isEmpty() {
        return values.isEmpty();
    }

    public Set<Long> sessionIds() {
        return values.stream().map(SessionMove::sessionId).collect(Collectors.toUnmodifiableSet());
    }

    /**
     * 일정에 모두 옮긴다. 하나라도 옮길 수 없으면 예외라 부르는 쪽은 그 일정을 저장하지 않는다.
     *
     * @throws com.ticketon.domain.error.RuleViolationException 옮길 수 없는 회차가 있으면({@link SessionMove#applyTo})
     */
    public void applyTo(EventSchedule schedule, Instant now) {
        Stream<SessionMove> later = values.stream().filter(SessionMoves::movesLater)
                .sorted(Comparator.comparing(SessionMove::after, CHRONOLOGICAL).reversed());
        Stream<SessionMove> earlier = values.stream().filter(move -> !movesLater(move)).sorted(Comparator.comparing(SessionMove::after, CHRONOLOGICAL));
        Stream.concat(later, earlier).forEach(move -> move.applyTo(schedule, now));
    }

    private static boolean movesLater(SessionMove move) {
        return CHRONOLOGICAL.compare(move.after(), move.before()) > 0;
    }

    /** 취소된 회차를 뺀다 — 장소 변경을 기다리는 사이 일부 회차가 취소돼도 나머지는 옮긴다. */
    SessionMoves withoutCancelled(EventSchedule schedule) {
        return new SessionMoves(values.stream().filter(move -> !schedule.session(move.sessionId()).isCancelled()).toList());
    }
}
