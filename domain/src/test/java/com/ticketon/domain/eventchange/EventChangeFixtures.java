package com.ticketon.domain.eventchange;

import com.ticketon.common.KoreanTime;
import com.ticketon.domain.event.EventDate;
import com.ticketon.domain.event.EventSchedule;
import com.ticketon.domain.event.EventSession;
import com.ticketon.domain.event.OperatingHours;
import com.ticketon.domain.event.SessionMode;
import com.ticketon.domain.event.SessionPriceAdjustment;
import com.ticketon.domain.event.SessionTimes;
import com.ticketon.domain.event.TimedSessionTime;
import com.ticketon.domain.payment.PaymentHistory;
import com.ticketon.domain.pricing.DiscountKind;
import com.ticketon.domain.pricing.Money;
import com.ticketon.domain.pricing.SessionPrice;
import com.ticketon.domain.pricing.TicketPrice;
import com.ticketon.domain.ticket.QrKey;
import com.ticketon.domain.ticket.Ticket;
import com.ticketon.domain.ticket.TicketParent;
import com.ticketon.domain.ticket.TicketParentNumber;
import com.ticketon.domain.ticket.TicketSession;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;

/** 행사 변경 · 취소 테스트에 쓰는 문서 속 행사와 티켓(docs/04, docs/08). 티켓은 저장된 것으로 id가 있다. */
final class EventChangeFixtures {

    static final TicketParent BOOKING = TicketParent.booking(91L, TicketParentNumber.of("0091"));
    static final TicketParent INVITATION = TicketParent.invitation(55L, TicketParentNumber.of("5521"));
    static final long MAY_3 = 503L;
    static final long MAY_4 = 504L;
    static final long MAY_5 = 505L;
    static final Instant BOUGHT = korean(2026, 4, 1, 14, 0);
    static final Instant NOW = korean(2026, 4, 25, 10, 0);

    private EventChangeFixtures() {
    }

    static Instant korean(int year, int month, int day, int hour, int minute) {
        return KoreanTime.toInstant(LocalDateTime.of(year, month, day, hour, minute));
    }

    /** 5/3~5/5 페스티벌, 종일형 12:00~22:00. */
    static EventSchedule festival() {
        return EventSchedule.restore(8L, SessionMode.ALL_DAY, OperatingHours.of(LocalTime.of(12, 0), LocalTime.of(22, 0)),
                List.of(allDay(53, 3, MAY_3), allDay(54, 4, MAY_4), allDay(55, 5, MAY_5)));
    }

    private static EventDate allDay(long dateId, int day, long sessionId) {
        return EventDate.restore(dateId, LocalDate.of(2026, 5, day), null,
                List.of(EventSession.restore(sessionId, null, null, SessionPriceAdjustment.none(), null)));
    }

    /** 5/1부터 날마다 19:30~21:30 한 회차씩. 회차 id는 1부터다. */
    static EventSchedule play(int sessions) {
        return EventSchedule.restore(7L, SessionMode.TIMED, null, IntStream.rangeClosed(1, sessions)
                .mapToObj(day -> EventDate.restore(100 + day, LocalDate.of(2026, 5, day), null, List.of(EventSession.restore(day,
                        TimedSessionTime.of(LocalTime.of(19, 30), LocalTime.of(21, 30)), null, SessionPriceAdjustment.none(), null))))
                .toList());
    }

    /** 19:30~21:30 회차. */
    static SessionTimes evening() {
        EventSchedule schedule = play(1);
        return schedule.timesOf(schedule.session(1));
    }

    /** 금 40,000 + 토 50,000 + 일 50,000 = 140,000원 → 7% → 130,200원. */
    static Ticket festivalPass(long id, int sequence) {
        return pass(id, sequence, 40_000, 50_000, 50_000, new TicketPrice(Money.of(130_200), DiscountKind.NONE, Money.ZERO));
    }

    /** 35,000원 × 3 → 10% → 94,500원 − 쿠폰 5,000원 = 89,500원. */
    static Ticket couponPass(long id, int sequence) {
        return pass(id, sequence, 35_000, 35_000, 35_000, new TicketPrice(Money.of(94_500), DiscountKind.COUPON, Money.of(5_000)));
    }

    private static Ticket pass(long id, int sequence, long friday, long saturday, long sunday, TicketPrice price) {
        return Ticket.restore(id, BOOKING, sequence, List.of(purchased(MAY_3, friday), purchased(MAY_4, saturday), purchased(MAY_5, sunday)),
                4L, null, price, Money.ZERO, Set.of(), false, null, keyOf(id));
    }

    static Ticket dayTicket(long id, int sequence, long sessionId, long won) {
        return Ticket.restore(id, BOOKING, sequence, List.of(purchased(sessionId, won)), 4L, null,
                new TicketPrice(Money.of(won), DiscountKind.NONE, Money.ZERO), Money.ZERO, Set.of(), false, null, keyOf(id));
    }

    static Ticket invited(long id, long... sessionIds) {
        return Ticket.restore(id, INVITATION, 1, Arrays.stream(sessionIds).mapToObj(TicketSession::invited).toList(), 4L, null, null,
                Money.ZERO, Set.of(), false, null, keyOf(id));
    }

    static PaymentHistory paid(Ticket... tickets) {
        return PaymentHistory.startWithBookingPayment(List.of(tickets), BOUGHT);
    }

    private static TicketSession purchased(long sessionId, long won) {
        return TicketSession.purchased(sessionId, new SessionPrice(Money.of(won)));
    }

    private static QrKey keyOf(long ticketId) {
        return QrKey.issue(String.format("%0" + QrKey.LENGTH + "d", ticketId));
    }
}
