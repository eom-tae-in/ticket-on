package com.ticketon.domain.invitation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.event.EventDate;
import com.ticketon.domain.event.EventSchedule;
import com.ticketon.domain.event.EventSession;
import com.ticketon.domain.event.EventStatus;
import com.ticketon.domain.event.OperatingHours;
import com.ticketon.domain.event.SessionMode;
import com.ticketon.domain.event.SessionPriceAdjustment;
import com.ticketon.domain.event.TimedSessionTime;
import com.ticketon.domain.ticket.QrKey;
import com.ticketon.domain.ticket.Ticket;
import com.ticketon.domain.ticket.TicketParentNumber;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.OptionalLong;
import java.util.Set;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

@DisplayName("초대권을 발권하고 회수할 수 있는 때 — 판매 대기부터 그 회차가 끝날 때까지")
class InvitationPeriodTest {

    private static final long EVENT_ID = 7L;
    private static final LocalDate MARCH_15 = LocalDate.of(2027, 3, 15);
    private static final LocalDate MARCH_22 = LocalDate.of(2027, 3, 22);

    /** 3/15 14:00 · 19:00, 3/22 19:00(취소됨 20:00). */
    private static final EventSchedule PLAY = EventSchedule.restore(EVENT_ID, SessionMode.TIMED, null, List.of(
            EventDate.restore(11, MARCH_15, null, List.of(session(101, 14, null), session(102, 19, null))),
            EventDate.restore(12, MARCH_22, null, List.of(session(103, 19, null), session(104, 20, Instant.parse("2027-03-01T00:00:00Z"))))));

    private static EventSession session(long id, int startHour, Instant cancelledAt) {
        return EventSession.restore(id, TimedSessionTime.of(LocalTime.of(startHour, 0), LocalTime.of(startHour + 2, 0)),
                null, SessionPriceAdjustment.none(), cancelledAt);
    }

    private static Instant korean(LocalDate date, int hour, int minute) {
        return date.atTime(hour, minute).atZone(ZoneId.of("Asia/Seoul")).toInstant();
    }

    private static Ticket ticketFor(Long... sessionIds) {
        return Ticket.issueForInvitation(55L, TicketParentNumber.of("5521"), 1, 3L, OptionalLong.empty(), List.of(sessionIds),
                new QrKey("Q".repeat(QrKey.LENGTH)));
    }

    private static void assertRejected(ThrowingCallable action, InvitationErrorCode expected) {
        assertThatExceptionOfType(RuleViolationException.class).isThrownBy(action)
                .satisfies(exception -> assertThat(exception.errorCode()).isEqualTo(expected));
    }

    @Nested
    @DisplayName("행사 상태")
    class Status {

        @Test
        @DisplayName("작성 중에는 확인해도 발권하지 못한다")
        void draft() {
            assertRejected(() -> InvitationPeriod.requireIssuable(EventStatus.DRAFT, true), InvitationErrorCode.DRAFT_EVENT_NOT_INVITABLE);
        }

        @Test
        @DisplayName("판매 대기에는 수정 제한이 걸린다는 확인을 받는다")
        void awaitingOpen() {
            assertRejected(() -> InvitationPeriod.requireIssuable(EventStatus.AWAITING_OPEN, false),
                    InvitationErrorCode.INVITATION_CONFIRMATION_REQUIRED);
            assertThatCode(() -> InvitationPeriod.requireIssuable(EventStatus.AWAITING_OPEN, true)).doesNotThrowAnyException();
        }

        @ParameterizedTest
        @EnumSource(names = {"ON_SALE", "SALES_PAUSED", "SALES_CLOSED"})
        @DisplayName("판매를 시작한 뒤에는 묻지 않는다 — 판매가 끝난 뒤에도 발권한다")
        void afterOpen(EventStatus status) {
            assertThatCode(() -> InvitationPeriod.requireIssuable(status, false)).doesNotThrowAnyException();
        }

        @ParameterizedTest
        @EnumSource(names = {"ENDED", "SETTLED", "CANCELLED"})
        @DisplayName("지난 행사는 발권도 회수도 하지 못한다")
        void finished(EventStatus status) {
            assertRejected(() -> InvitationPeriod.requireIssuable(status, true), InvitationErrorCode.SESSION_NOT_INVITABLE);
            assertRejected(() -> InvitationPeriod.requireRecallable(status, PLAY, ticketFor(101L), korean(MARCH_15, 10, 0)),
                    InvitationErrorCode.SESSION_NOT_INVITABLE);
        }
    }

    @Nested
    @DisplayName("회차")
    class Sessions {

        @Test
        @DisplayName("당일 평론가 — 공연이 시작한 뒤에도 끝나기 전이면 부르고, 끝나면 못 부른다")
        void criticOnTheDay() {
            assertThat(InvitationPeriod.requireOpenSessions(PLAY, Set.of(102L), korean(MARCH_15, 20, 59))).containsExactly(102L);
            assertRejected(() -> InvitationPeriod.requireOpenSessions(PLAY, Set.of(102L), korean(MARCH_15, 21, 0)),
                    InvitationErrorCode.SESSION_NOT_INVITABLE);
        }

        @Test
        @DisplayName("종일형은 그날 운영이 끝날 때까지다")
        void allDay() {
            EventSchedule festival = EventSchedule.restore(EVENT_ID, SessionMode.ALL_DAY, OperatingHours.of(LocalTime.of(11, 0), LocalTime.of(22, 0)),
                    List.of(EventDate.restore(11, MARCH_15, null, List.of(EventSession.restore(201, null, null,
                            SessionPriceAdjustment.none(), null)))));

            assertThat(InvitationPeriod.requireOpenSessions(festival, Set.of(201L), korean(MARCH_15, 21, 59))).containsExactly(201L);
            assertRejected(() -> InvitationPeriod.requireOpenSessions(festival, Set.of(201L), korean(MARCH_15, 22, 0)),
                    InvitationErrorCode.SESSION_NOT_INVITABLE);
        }

        @Test
        @DisplayName("여러 날은 날짜 순으로 돌려주고, 같은 날 두 회차 · 취소된 회차 · 없는 회차는 막는다")
        void severalDays() {
            Instant now = korean(MARCH_15, 10, 0);

            assertThat(InvitationPeriod.requireOpenSessions(PLAY, Set.of(103L, 101L), now)).containsExactly(101L, 103L);
            assertRejected(() -> InvitationPeriod.requireOpenSessions(PLAY, Set.of(101L, 102L), now), InvitationErrorCode.ONE_SESSION_PER_DATE);
            assertRejected(() -> InvitationPeriod.requireOpenSessions(PLAY, Set.of(104L), now), InvitationErrorCode.SESSION_NOT_INVITABLE);
            assertThatExceptionOfType(NotFoundException.class)
                    .isThrownBy(() -> InvitationPeriod.requireOpenSessions(PLAY, Set.of(999L), now));
        }

        @Test
        @DisplayName("당일 게스트 회수 — 회차가 끝나기 전까지. 여러 날 초대는 하루라도 남으면 된다")
        void recall() {
            Instant afterFirstDay = korean(MARCH_15, 23, 0);

            assertThatCode(() -> InvitationPeriod.requireRecallable(EventStatus.ON_SALE, PLAY, ticketFor(101L, 103L), afterFirstDay))
                    .doesNotThrowAnyException();
            assertRejected(() -> InvitationPeriod.requireRecallable(EventStatus.ON_SALE, PLAY, ticketFor(102L), afterFirstDay),
                    InvitationErrorCode.SESSION_NOT_INVITABLE);
        }
    }
}
