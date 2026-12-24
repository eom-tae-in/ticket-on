package com.ticketon.domain.eventchange;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ticketon.domain.error.ErrorCode;
import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.event.EventErrorCode;
import com.ticketon.domain.event.EventSchedule;
import com.ticketon.domain.event.Venue;
import com.ticketon.domain.eventchange.SessionMove.DateAndTime;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("연기 · 장소 변경 신청")
class EventChangeRequestTest {

    private static final LocalTime START = LocalTime.of(19, 30);
    private static final LocalTime END = LocalTime.of(21, 30);
    private static final ChangeReason REASON = new ChangeReason("극장 설비 고장으로 옮깁니다.");

    @Test
    @DisplayName("새 회차를 만들지 않고 그 회차의 날짜를 고친다")
    void keepsSession() {
        EventSchedule schedule = EventChangeFixtures.play(3);
        SessionMove move = SessionMove.plan(schedule, 1, on(8), EventChangeFixtures.NOW);

        new SessionMoves(List.of(move)).applyTo(schedule, EventChangeFixtures.NOW);

        assertThat(move.before()).isEqualTo(on(1));
        assertThat(DateAndTime.of(schedule, 1)).isEqualTo(on(8));
        assertThat(schedule.sessions()).hasSize(3);
    }

    @Test
    @DisplayName("사흘 내리 하루씩 미루면 서로 자리를 비켜 준다")
    void shiftsAll() {
        EventSchedule schedule = EventChangeFixtures.play(3);
        SessionMoves moves = new SessionMoves(List.of(move(schedule, 1, 2), move(schedule, 2, 3), move(schedule, 3, 4)));

        moves.applyTo(schedule, EventChangeFixtures.NOW);

        assertThat(List.of(1L, 2L, 3L)).extracting(id -> DateAndTime.of(schedule, id)).containsExactly(on(2), on(3), on(4));
    }

    @Test
    @DisplayName("지난 때나 지금과 같은 때로는 옮기지 못하고, 시작한 회차는 옮기지 못한다")
    void rejectsImpossibleMove() {
        EventSchedule schedule = EventChangeFixtures.play(2);

        assertRejected(() -> SessionMove.plan(schedule, 1, on(1), EventChangeFixtures.NOW), EventChangeErrorCode.SESSION_MOVE_SAME_AS_CURRENT);
        assertRejected(() -> SessionMove.plan(schedule, 1, on(9), EventChangeFixtures.korean(2026, 5, 1, 20, 0)),
                EventChangeErrorCode.SESSION_ALREADY_STARTED);
        assertRejected(() -> SessionMove.plan(schedule, 1, new DateAndTime(LocalDate.of(2026, 5, 9), null, null), EventChangeFixtures.NOW),
                EventErrorCode.SESSION_START_TIME_REQUIRED);
        SessionMoves past = new SessionMoves(List.of(SessionMove.plan(schedule, 1, new DateAndTime(LocalDate.of(2026, 4, 20), START, END),
                EventChangeFixtures.NOW)));
        assertRejected(() -> past.applyTo(schedule, EventChangeFixtures.NOW), EventChangeErrorCode.SESSION_MOVE_IN_PAST);
    }

    @Test
    @DisplayName("장소 변경은 아직 끝나지 않은 회차에만 걸린다")
    void venueAffectsRemaining() {
        EventSchedule schedule = EventChangeFixtures.play(3);
        EventChangeRequest request = venueChange();

        assertThat(request.affectedSessionIds(schedule, EventChangeFixtures.korean(2026, 5, 1, 21, 30))).containsExactlyInAnyOrder(2L, 3L);
        assertRejected(() -> request.affectedSessionIds(schedule, EventChangeFixtures.korean(2026, 5, 3, 22, 0)),
                EventChangeErrorCode.NO_SESSION_TO_CHANGE);
    }

    @Test
    @DisplayName("거둔 신청은 다시 처리하지 못한다")
    void closedOnce() {
        EventChangeRequest request = venueChange();
        request.withdraw(EventChangeFixtures.NOW);

        assertThat(request.closedAt()).contains(EventChangeFixtures.NOW);
        assertRejected(() -> request.withdraw(EventChangeFixtures.NOW), EventChangeErrorCode.CHANGE_REQUEST_ALREADY_CLOSED);
    }

    private static EventChangeRequest venueChange() {
        VenueMove move = new VenueMove(new Venue("새벽 소극장", "종로구 대학로 1"), new Venue("소극장 물결", "종로구 대학로 12"), " ", null);
        assertThat(move.venueDetails()).isNull();
        return EventChangeRequest.restore(7, 7, move, SessionMoves.none(), null, REASON, 3, EventChangeFixtures.BOUGHT,
                EventChangeRequestStatus.REQUESTED, null, null);
    }

    private static SessionMove move(EventSchedule schedule, long sessionId, int day) {
        return SessionMove.plan(schedule, sessionId, on(day), EventChangeFixtures.NOW);
    }

    private static DateAndTime on(int day) {
        return new DateAndTime(LocalDate.of(2026, 5, day), START, END);
    }

    private static void assertRejected(ThrowingCallable action, ErrorCode expected) {
        assertThatThrownBy(action).isInstanceOfSatisfying(RuleViolationException.class,
                rejected -> assertThat(rejected.errorCode()).isEqualTo(expected));
    }
}
