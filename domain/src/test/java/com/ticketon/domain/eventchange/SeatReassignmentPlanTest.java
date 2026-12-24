package com.ticketon.domain.eventchange;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.event.BlockAngle;
import com.ticketon.domain.event.BlockName;
import com.ticketon.domain.event.BlockSize;
import com.ticketon.domain.event.CanvasPoint;
import com.ticketon.domain.event.FloorPlan;
import com.ticketon.domain.event.Seat;
import com.ticketon.domain.event.SeatAttribute;
import com.ticketon.domain.event.SeatBlock;
import com.ticketon.domain.event.SeatNumber;
import com.ticketon.domain.event.Zone;
import com.ticketon.domain.event.ZoneBasePrice;
import com.ticketon.domain.event.ZoneColor;
import com.ticketon.domain.event.ZoneKind;
import com.ticketon.domain.event.ZoneName;
import com.ticketon.domain.pricing.Money;
import com.ticketon.domain.ticket.QrKey;
import com.ticketon.domain.ticket.Ticket;
import com.ticketon.domain.ticket.TicketParent;
import com.ticketon.domain.ticket.TicketParentNumber;
import com.ticketon.domain.ticket.TicketSession;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** 좌석 id는 열 · 번호를 이어 쓴다 — 지금 도면 2열 3번은 203, 새 도면은 앞에 9를 붙여 9203. */
@DisplayName("새 배치도로 재배정 — 같은 구역, 일행은 붙여서, 앞자리는 앞자리로")
class SeatReassignmentPlanTest {

    private static final long SATURDAY = 1L;
    private static final long SUNDAY = 2L;
    private static final FloorPlan CURRENT = plan(0, 3, 4, "R석", 50_000);

    private static FloorPlan plan(long base, int rows, int columns, String zoneName, long price) {
        long zoneId = base + 1;
        List<Seat> seats = new ArrayList<>();
        for (int row = 1; row <= rows; row++) {
            for (int number = 1; number <= columns; number++) {
                seats.add(Seat.restore(base + row * 100L + number, SeatNumber.of(row, number), zoneId, SeatAttribute.GENERAL, true));
            }
        }
        return FloorPlan.restore(base + 7, List.of(Zone.restore(zoneId, ZoneKind.DESIGNATED, ZoneName.of(zoneName), ZoneColor.of("#E5484D"),
                ZoneBasePrice.of(price), null)), List.of(SeatBlock.restore(base + 1, BlockName.of("1층"), BlockSize.of(rows, columns),
                CanvasPoint.of(0, 0), BlockAngle.NONE, seats)), null);
    }

    /** 티켓 id는 좌석 id와 같다(일요일은 뒤에 붙인 1000번대). */
    private static List<Ticket> party(long invitationId, long sessionId, long... seatIds) {
        List<Ticket> tickets = new ArrayList<>();
        for (int index = 0; index < seatIds.length; index++) {
            tickets.add(Ticket.restore((sessionId - 1) * 1000 + seatIds[index],
                    TicketParent.invitation(invitationId, TicketParentNumber.of("I" + invitationId)), index + 1,
                    List.of(TicketSession.invited(sessionId)), 1L, seatIds[index], null, Money.ZERO, Set.of(), false,
                    null, QrKey.issue("A".repeat(QrKey.LENGTH))));
        }
        return tickets;
    }

    @SafeVarargs
    private static List<Ticket> all(List<Ticket>... parties) {
        return List.of(parties).stream().flatMap(List::stream).toList();
    }

    @Test
    @DisplayName("원래 앞자리였던 일행부터 새 앞자리에 앉고, 한 열에 못 앉는 일행은 다음 열로 간다")
    void keepsOrderAndParties() {
        SeatReassignmentPlan plan = SeatReassignmentPlan.of(CURRENT, plan(9000, 3, 5, "R석", 50_000),
                all(party(30, SATURDAY, 301, 302), party(10, SATURDAY, 101, 102, 103), party(20, SATURDAY, 201, 202, 203)), Map.of());

        assertThat(plan.shortages()).isEmpty();
        assertThat(plan.seatOfTicket()).isEqualTo(Map.of(101L, 9101L, 102L, 9102L, 103L, 9103L, 201L, 9201L, 202L, 9202L, 203L, 9203L,
                301L, 9104L, 302L, 9105L));
        assertThat(plan.assignments().getFirst()).isEqualTo(new SeatReassignment(101, 101, 9101));
    }

    @Test
    @DisplayName("이어진 자리가 없으면 나눠 앉힌다 — 자리가 있는데 막지 않는다")
    void splitsWhenNoAdjacentSeats() {
        SeatReassignmentPlan plan = SeatReassignmentPlan.of(CURRENT, plan(9000, 6, 1, "R석", 50_000),
                party(10, SATURDAY, 101, 102, 103, 104), Map.of());

        assertThat(plan.seatOfTicket().values()).containsExactlyInAnyOrder(9101L, 9201L, 9301L, 9401L);
    }

    @Test
    @DisplayName("회차마다 따로 앉히고, 모자란 회차와 구역을 알린다")
    void shortages() {
        FloorPlan small = plan(9000, 1, 2, "R석", 50_000);
        SeatReassignmentPlan plan = SeatReassignmentPlan.of(CURRENT, small, all(party(10, SATURDAY, 101, 102, 103), party(20, SUNDAY, 101)),
                Map.of());

        assertThat(plan.shortages()).containsExactly(new SeatReassignmentPlan.Shortage(SATURDAY, ZoneName.of("R석"), 3, 2));
        assertThat(plan.seatOfTicket()).isEqualTo(Map.of(1101L, 9101L));
        assertThatThrownBy(plan::requireEnoughSeats).isInstanceOfSatisfying(RuleViolationException.class,
                refused -> assertThat(refused.errorCode()).isEqualTo(EventChangeErrorCode.NEW_FLOOR_PLAN_SHORT_OF_SEATS));
    }

    @Test
    @DisplayName("주최자가 정한 자리는 지키고 나머지를 채운다. 쓸 수 없는 자리를 골랐으면 알린다")
    void chosenSeats() {
        List<Ticket> tickets = all(party(10, SATURDAY, 101, 102), party(20, SATURDAY, 201));
        FloorPlan drawn = plan(9000, 2, 3, "R석", 50_000);
        Map<Long, Long> chosen = Map.of(201L, 9101L);

        SeatReassignmentPlan plan = SeatReassignmentPlan.of(CURRENT, drawn, tickets, chosen).requireKept(chosen);

        assertThat(plan.seatOfTicket()).isEqualTo(Map.of(201L, 9101L, 101L, 9102L, 102L, 9103L));
        for (Map<Long, Long> wrong : List.of(Map.of(201L, 9999L), Map.of(101L, 9101L, 102L, 9101L), Map.of(777L, 9101L))) {
            assertThatThrownBy(() -> SeatReassignmentPlan.of(CURRENT, drawn, tickets, wrong).requireKept(wrong))
                    .isInstanceOfSatisfying(RuleViolationException.class,
                            refused -> assertThat(refused.errorCode()).isEqualTo(EventChangeErrorCode.REASSIGNED_SEAT_NOT_USABLE));
        }
    }

    @Test
    @DisplayName("구역의 이름이나 가격이 다르면 같은 구역이 아니다")
    void sameZones() {
        assertThat(CURRENT.hasSameZonesAs(plan(9000, 1, 1, "R석", 50_000))).isTrue();
        assertThat(CURRENT.hasSameZonesAs(plan(9000, 1, 1, "S석", 50_000))).isFalse();
        assertThat(CURRENT.hasSameZonesAs(plan(9000, 1, 1, "R석", 60_000))).isFalse();
    }
}
