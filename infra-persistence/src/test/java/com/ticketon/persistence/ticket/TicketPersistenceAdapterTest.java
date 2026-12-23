package com.ticketon.persistence.ticket;

import static com.ticketon.persistence.jooq.Tables.TICKET;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import com.ticketon.domain.pricing.DiscountKind;
import com.ticketon.domain.pricing.Money;
import com.ticketon.domain.pricing.SessionPrice;
import com.ticketon.domain.pricing.TicketPrice;
import com.ticketon.domain.ticket.DeductionExemptionCause;
import com.ticketon.domain.ticket.PreviousQrKey;
import com.ticketon.domain.ticket.QrKey;
import com.ticketon.domain.ticket.Ticket;
import com.ticketon.domain.ticket.TicketCancellationReason;
import com.ticketon.domain.ticket.TicketParentKind;
import com.ticketon.domain.ticket.TicketParentNumber;
import com.ticketon.domain.ticket.TicketSession;
import com.ticketon.persistence.inventory.InventoryRows;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.OptionalLong;
import java.util.Set;
import org.flywaydb.core.Flyway;
import org.jooq.CloseableDSLContext;
import org.jooq.exception.IntegrityConstraintViolationException;
import org.jooq.impl.DSL;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** 진짜 PostgreSQL에서 티켓을 저장하고 되살린다 — 극단 새벽(docs/15 박정훈)의 3일 공연. Docker가 없는 환경에서는 건너뛴다. */
@Testcontainers(disabledWithoutDocker = true)
@DisplayName("티켓 저장소 (진짜 PostgreSQL)")
class TicketPersistenceAdapterTest {

    private static final Instant NOW = Instant.parse("2026-03-01T03:00:00Z");
    private static final TicketParentNumber BOOKING_NUMBER = TicketParentNumber.of("T7K2M9Q4");
    private static final long BOOKING_ID = 7;

    @Container
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    private static CloseableDSLContext dsl;
    private static TicketPersistenceAdapter tickets;

    private long play;
    private long friday;
    private long saturday;
    private long sunday;
    private long seatZone;
    private long standing;
    private List<Long> seats;

    @BeforeAll
    static void migrate() {
        Flyway.configure()
                .dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
                .load()
                .migrate();
        dsl = DSL.using(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
        tickets = new TicketPersistenceAdapter(dsl);
    }

    @AfterAll
    static void close() {
        dsl.close();
    }

    @BeforeEach
    void openPlay() {
        InventoryRows rows = new InventoryRows(dsl);
        play = rows.freshPlay();
        friday = rows.eveningSession(play, LocalDate.of(2026, 3, 13));
        saturday = rows.eveningSession(play, LocalDate.of(2026, 3, 14));
        sunday = rows.eveningSession(play, LocalDate.of(2026, 3, 15));
        seatZone = rows.designatedZone(play, "S석");
        seats = rows.seats(play, seatZone, "1층", 3);
        standing = rows.quantityZone(play, "스탠딩A", 50);
    }

    @Test
    @DisplayName("묶음권 티켓은 회차 3개와 산 때의 가격, 포기한 날, 돌려준 금액, 면제를 그대로 되살린다")
    void bundleTicket() {
        Ticket added = tickets.addAll(play, List.of(bundle(1, 'a'))).getFirst();
        added.forfeitSession(saturday, NOW);
        added.recordPartialRefund(added.dayShare(saturday));
        added.exemptFromDeduction(DeductionExemptionCause.POSTPONEMENT);
        added.exemptFromDeduction(DeductionExemptionCause.VENUE_CHANGE);
        tickets.update(added);

        Ticket found = tickets.findByIdForUpdate(idOf(added)).orElseThrow();

        assertThat(found).usingRecursiveComparison().isEqualTo(added);
        assertThat(found.sessionIds()).containsExactly(friday, saturday, sunday);
        assertThat(found.isForfeited(saturday)).isTrue();
        assertThat(found.isForfeited(sunday)).isFalse();
        assertThat(found.partiallyRefundedAmount()).isEqualTo(Money.of(46_500));
    }

    @Test
    @DisplayName("한 예매 건의 티켓은 순번 순서로, 취소된 것도 함께 나오고 같은 번호의 초대권과 섞이지 않는다")
    void byParent() {
        List<Ticket> booked = tickets.addAll(play, List.of(seat(2, seats.get(1), 'b'), seat(1, seats.get(0), 'a')));
        tickets.addAll(play, List.of(invitation(seats.get(2), 'c')));
        booked.getFirst().cancel(TicketCancellationReason.AUDIENCE_CANCELLATION, NOW);
        tickets.update(booked.getFirst());

        assertThat(tickets.findByParent(TicketParentKind.BOOKING, BOOKING_ID))
                .usingRecursiveFieldByFieldElementComparator().containsExactly(booked.get(1), booked.get(0));
        assertThat(tickets.findByParentForUpdate(TicketParentKind.INVITATION, BOOKING_ID)).singleElement()
                .satisfies(ticket -> assertThat(ticket.price()).isEmpty());
    }

    @Test
    @DisplayName("열쇠를 바꾸면 새 열쇠는 지금 열쇠로, 옛 열쇠들은 재발행 전 열쇠로 같은 티켓을 찾는다")
    void reissuedKeys() {
        Ticket ticket = tickets.addAll(play, List.of(seat(1, seats.get(0), 'a'))).getFirst();
        tickets.replaceQrKey(ticket, ticket.reissueKey(key('b'), NOW));
        tickets.replaceQrKey(ticket, ticket.reissueKey(key('c'), NOW.plusSeconds(60)));

        assertThat(tickets.findByCurrentQrKey(key('c'))).get().usingRecursiveComparison().isEqualTo(ticket);
        assertThat(tickets.findByCurrentQrKey(key('a'))).isEmpty();
        for (char old : new char[] {'a', 'b'}) {
            assertThat(tickets.findByPreviousQrKey(key(old))).get().usingRecursiveComparison().isEqualTo(ticket);
        }
        assertThat(tickets.findByPreviousQrKey(key('c'))).isEmpty();
        assertThat(tickets.findByPreviousQrKey(key('z'))).isEmpty();
        assertThatIllegalArgumentException().isThrownBy(() -> tickets.replaceQrKey(ticket, new PreviousQrKey(key('a'), NOW)));
    }

    @Test
    @DisplayName("취소된 티켓만 걸린 좌석 · 회차 · 구역에는 살아 있는 티켓이 없고, 행사에는 티켓이 있었던 것으로 남는다")
    void liveTickets() {
        assertThat(tickets.existsAnyTicketInEvent(play)).isFalse();
        List<Ticket> added = tickets.addAll(play, List.of(seat(1, seats.get(0), 'a'), seat(2, seats.get(1), 'b')));

        assertThat(tickets.findSeatIdsWithLiveTicket(Set.copyOf(seats))).containsExactlyInAnyOrder(seats.get(0), seats.get(1));

        added.forEach(ticket -> {
            ticket.cancel(TicketCancellationReason.AUDIENCE_CANCELLATION, NOW);
            tickets.update(ticket);
        });
        assertThat(tickets.findSeatIdsWithLiveTicket(Set.copyOf(seats))).isEmpty();
        assertThat(tickets.existsLiveTicketInSession(saturday)).isFalse();
        assertThat(tickets.existsLiveTicketInZone(seatZone)).isFalse();
        assertThat(tickets.existsAnyTicketInEvent(play)).isTrue();
    }

    @Test
    @DisplayName("묶음권은 고른 회차마다 걸려 있고, 포기한 날의 회차에도 살아 있는 티켓이다")
    void bundleHoldsEverySession() {
        Ticket ticket = tickets.addAll(play, List.of(bundle(1, 'a'))).getFirst();
        ticket.forfeitSession(sunday, NOW);
        tickets.update(ticket);

        assertThat(List.of(friday, saturday, sunday)).allMatch(tickets::existsLiveTicketInSession);
        assertThat(tickets.existsLiveTicketInZone(standing)).isTrue();
        assertThat(tickets.existsLiveTicketInZone(seatZone)).isFalse();
    }

    @Test
    @DisplayName("같은 열쇠나 같은 순번의 티켓은 표가 받지 않고, 저장 전 티켓은 고쳐 쓸 수 없다")
    void rejected() {
        tickets.addAll(play, List.of(seat(1, seats.get(0), 'a')));

        assertThatExceptionOfType(IntegrityConstraintViolationException.class)
                .isThrownBy(() -> tickets.addAll(play, List.of(seat(2, seats.get(1), 'a'))));
        assertThatExceptionOfType(IntegrityConstraintViolationException.class)
                .isThrownBy(() -> tickets.addAll(play, List.of(seat(1, seats.get(1), 'b'))));
        assertThatIllegalArgumentException().isThrownBy(() -> tickets.update(seat(2, seats.get(1), 'b')));
        assertThat(dsl.fetchCount(TICKET)).isEqualTo(1);
    }

    private Ticket seat(int sequence, long seatId, char key) {
        return Ticket.issueForBooking(BOOKING_ID, BOOKING_NUMBER, sequence, seatZone, OptionalLong.of(seatId),
                List.of(TicketSession.purchased(saturday, price(50_000))),
                new TicketPrice(Money.of(50_000), DiscountKind.EARLY_BIRD, Money.of(5_000)), key(key));
    }

    /** 40,000 + 50,000 + 50,000 = 140,000원에 7% 할인 — 130,200원(docs/08 "묶음권 중 하루가 취소되면"). */
    private Ticket bundle(int sequence, char key) {
        return Ticket.issueForBooking(BOOKING_ID, BOOKING_NUMBER, sequence, standing, OptionalLong.empty(),
                List.of(TicketSession.purchased(friday, price(40_000)), TicketSession.purchased(saturday, price(50_000)),
                        TicketSession.purchased(sunday, price(50_000))),
                new TicketPrice(Money.of(130_200), DiscountKind.NONE, Money.ZERO), key(key));
    }

    private Ticket invitation(long seatId, char key) {
        return Ticket.issueForInvitation(BOOKING_ID, TicketParentNumber.of("INV-1"), 1, seatZone, OptionalLong.of(seatId),
                List.of(saturday), key(key));
    }

    private static SessionPrice price(long won) {
        return new SessionPrice(Money.of(won));
    }

    private static QrKey key(char letter) {
        return new QrKey(String.valueOf(letter).repeat(QrKey.LENGTH));
    }

    private static long idOf(Ticket ticket) {
        return ticket.id().orElseThrow();
    }
}
