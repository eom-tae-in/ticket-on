package com.ticketon.domain.checkin;

import com.ticketon.common.KoreanTime;
import com.ticketon.domain.event.AgeRestriction;
import com.ticketon.domain.event.BookingSettings;
import com.ticketon.domain.event.CancellationPolicy;
import com.ticketon.domain.event.Event;
import com.ticketon.domain.event.EventBasicInformation;
import com.ticketon.domain.event.EventCategoryCatalog;
import com.ticketon.domain.event.EventDate;
import com.ticketon.domain.event.EventPoster;
import com.ticketon.domain.event.EventPublicAddress;
import com.ticketon.domain.event.EventSchedule;
import com.ticketon.domain.event.EventSession;
import com.ticketon.domain.event.EventStatus;
import com.ticketon.domain.event.EventTitle;
import com.ticketon.domain.event.EventType;
import com.ticketon.domain.event.EventVisibilitySetting;
import com.ticketon.domain.event.EventWizardStep;
import com.ticketon.domain.event.OperatingHours;
import com.ticketon.domain.event.ReentrySetting;
import com.ticketon.domain.event.SessionMode;
import com.ticketon.domain.event.SessionPriceAdjustment;
import com.ticketon.domain.event.TimedSessionTime;
import com.ticketon.domain.event.Venue;
import com.ticketon.domain.pricing.DiscountKind;
import com.ticketon.domain.pricing.Money;
import com.ticketon.domain.pricing.SessionPrice;
import com.ticketon.domain.pricing.TicketPrice;
import com.ticketon.domain.ticket.QrKey;
import com.ticketon.domain.ticket.Ticket;
import com.ticketon.domain.ticket.TicketParentNumber;
import com.ticketon.domain.ticket.TicketSession;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.List;
import java.util.OptionalLong;
import java.util.Set;

/** 검표 테스트에 쓰는 문서 속 행사 — 3/14 · 3/15 연극(15:00 · 19:00, 19:00은 종료 시각을 비웠다)과 5/3 ~ 5/5 종일 페스티벌(12:00 ~ 22:00). */
final class CheckinFixtures {

    static final long EVENT_ID = 7L;

    static final long MARCH_14_15H = 1415L;
    static final long MARCH_14_19H = 1419L;
    static final long MARCH_15_15H = 1515L;
    static final long MARCH_15_19H = 1519L;

    static final long MAY_3 = 503L;
    static final long MAY_4 = 504L;
    static final long MAY_5 = 505L;

    private CheckinFixtures() {
    }

    static Instant march(int day, int hour, int minute) {
        return KoreanTime.toInstant(LocalDateTime.of(2026, 3, day, hour, minute));
    }

    static Instant may(int day, int hour, int minute) {
        return KoreanTime.toInstant(LocalDateTime.of(2026, 5, day, hour, minute));
    }

    static EventSchedule play(Long... cancelledSessionIds) {
        Set<Long> cancelled = Set.of(cancelledSessionIds);
        return EventSchedule.restore(EVENT_ID, SessionMode.TIMED, null, List.of(
                playDate(314L, LocalDate.of(2026, 3, 14), MARCH_14_15H, MARCH_14_19H, cancelled),
                playDate(315L, LocalDate.of(2026, 3, 15), MARCH_15_15H, MARCH_15_19H, cancelled)));
    }

    private static EventDate playDate(long id, LocalDate date, long matinee, long evening, Set<Long> cancelled) {
        return EventDate.restore(id, date, null, List.of(
                session(matinee, TimedSessionTime.of(LocalTime.of(15, 0), LocalTime.of(17, 0)), cancelled),
                session(evening, TimedSessionTime.of(LocalTime.of(19, 0), null), cancelled)));
    }

    static EventSchedule festival(Long... cancelledSessionIds) {
        Set<Long> cancelled = Set.of(cancelledSessionIds);
        return EventSchedule.restore(EVENT_ID, SessionMode.ALL_DAY, OperatingHours.of(LocalTime.of(12, 0), LocalTime.of(22, 0)), List.of(
                EventDate.restore(53L, LocalDate.of(2026, 5, 3), null, List.of(session(MAY_3, null, cancelled))),
                EventDate.restore(54L, LocalDate.of(2026, 5, 4), null, List.of(session(MAY_4, null, cancelled))),
                EventDate.restore(55L, LocalDate.of(2026, 5, 5), null, List.of(session(MAY_5, null, cancelled)))));
    }

    private static EventSession session(long id, TimedSessionTime time, Set<Long> cancelled) {
        return EventSession.restore(id, time, null, SessionPriceAdjustment.none(), cancelled.contains(id) ? march(1, 10, 0) : null);
    }

    static Event event(EventStatus status) {
        return event(status, BookingSettings.defaults().reentry());
    }

    static Event event(EventStatus status, ReentrySetting reentry) {
        BookingSettings defaults = BookingSettings.defaults();
        Instant opened = march(1, 10, 0);
        return Event.restore(EVENT_ID, 12L, new EventPublicAddress("Xb3kQ9-_mN2pL7vR4tY8wZ1aC5dE6fG7"), new EventBasicInformation(
                        EventTitle.of("늦여름 페스티벌 2026"), EventType.FESTIVAL,
                        EventCategoryCatalog.initial().select(EventType.FESTIVAL, "음악", null), "인디 밴드 열두 팀이 사흘 동안 무대에 오릅니다.",
                        new Venue("늦여름 야외무대", "경기도 가평군 가평읍 강변로 3"), null, null, null),
                new EventPoster("Pq7rS2tU9vW4xY6zA1bC3dE5fG8hJ0kL.jpg"), EventVisibilitySetting.publicByDefault(),
                new BookingSettings(opened, defaults.bookingCloseLeadTime(), defaults.checkinOpenLeadTime(), defaults.seatsPerSelection(),
                        defaults.ticketsPerPerson(), defaults.sessionChoice(), reentry, AgeRestriction.none()),
                CancellationPolicy.standard(), status, opened, null, List.of(), EventWizardStep.ENTRANCES_AND_CHECKIN_ACCOUNTS, opened);
    }

    /** 스탠딩A 0091-2. 회차가 여럿이면 묶음권이다. */
    static Ticket ticket(long... sessionIds) {
        return ticket(OptionalLong.empty(), sessionIds);
    }

    static Ticket seatTicket(long sessionId) {
        return ticket(OptionalLong.of(127L), sessionId);
    }

    private static Ticket ticket(OptionalLong seatId, long... sessionIds) {
        List<TicketSession> sessions = Arrays.stream(sessionIds)
                .mapToObj(sessionId -> TicketSession.purchased(sessionId, new SessionPrice(Money.of(30_000))))
                .toList();
        return Ticket.issueForBooking(91L, TicketParentNumber.of("0091"), 2, 4L, seatId, sessions,
                new TicketPrice(Money.of(30_000L * sessions.size()), DiscountKind.NONE, Money.ZERO), QrKey.issue("A".repeat(QrKey.LENGTH)));
    }
}
