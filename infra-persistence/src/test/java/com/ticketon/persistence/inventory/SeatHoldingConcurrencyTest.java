package com.ticketon.persistence.inventory;

import static com.ticketon.persistence.jooq.Tables.EARLY_BIRD;
import static com.ticketon.persistence.jooq.Tables.SEAT_STOCK;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import com.ticketon.domain.inventory.EventInventory;
import com.ticketon.domain.inventory.QuantityZoneStock;
import com.ticketon.domain.inventory.SeatSaleStatus;
import com.ticketon.domain.inventory.SeatStock;
import com.ticketon.domain.pricing.DiscountKind;
import com.ticketon.domain.pricing.EarlyBirdUrgency;
import com.ticketon.domain.pricing.Money;
import com.ticketon.domain.pricing.SessionPrice;
import com.ticketon.domain.pricing.TicketPrice;
import com.ticketon.domain.ticket.QrKey;
import com.ticketon.domain.ticket.Ticket;
import com.ticketon.domain.ticket.TicketParentNumber;
import com.ticketon.domain.ticket.TicketSession;
import com.ticketon.persistence.event.FloorPlanPersistenceAdapter;
import com.ticketon.persistence.pricing.EarlyBirdPersistenceAdapter;
import com.ticketon.persistence.ticket.TicketPersistenceAdapter;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalLong;
import java.util.Set;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.IntFunction;
import org.flywaydb.core.Flyway;
import org.jooq.CloseableDSLContext;
import org.jooq.DSLContext;
import org.jooq.impl.DSL;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * 진짜 PostgreSQL에서 여러 연결이 한꺼번에 같은 자리를 잡는다 — 가짜 DB로는 잠금 동작을 볼 수 없다(docs/rules/persistence.md "동시성"). 요청마다
 * 연결과 트랜잭션이 따로이고, 모두 출발선에 선 뒤 함께 시작한다. Docker가 없는 환경에서는 건너뛴다.
 */
@Testcontainers(disabledWithoutDocker = true)
@DisplayName("자리 선점의 조건부 갱신 (진짜 PostgreSQL)")
class SeatHoldingConcurrencyTest {

    @Container
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    private static CloseableDSLContext dsl;

    private long play;
    private long evening;
    private long standing;
    private List<Long> seats;
    private List<Long> holds;

    @BeforeAll
    static void migrate() {
        Flyway.configure()
                .dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
                .load()
                .migrate();
        dsl = connect();
    }

    @AfterAll
    static void close() {
        dsl.close();
    }

    @BeforeEach
    void openSession() {
        InventoryRows rows = new InventoryRows(dsl);
        play = rows.freshPlay();
        evening = rows.eveningSession(play, LocalDate.of(2026, 3, 14));
        seats = rows.seats(play, rows.designatedZone(play, "S석"), "1층", 8);
        standing = rows.quantityZone(play, "스탠딩A", 5);
        new InventoryPersistenceAdapter(dsl).addSession(play, EventInventory.of(play, List.of())
                .addSession(evening, new FloorPlanPersistenceAdapter(dsl).findByEventId(play)));
        holds = rows.holds(play, evening, 20);
    }

    @Test
    @DisplayName("같은 좌석에 20명이 동시에 요청하면 한 명만 잡고, 진 19명은 그 좌석이 선점 중이라는 것을 돌려받는다")
    void oneWinnerForOneSeat() throws Exception {
        long seat = seats.getFirst();

        List<List<SeatStock>> results = race(20, index -> tx -> new SeatHoldingPersistenceAdapter(tx).holdSeats(evening, Set.of(seat), holds.get(index)));

        assertThat(results).filteredOn(List::isEmpty).hasSize(1);
        assertThat(results).filteredOn(lost -> !lost.isEmpty()).hasSize(19)
                .allSatisfy(lost -> assertThat(lost).singleElement().extracting(SeatStock::status).isEqualTo(SeatSaleStatus.HELD));
        assertThat(seatStatuses(SeatSaleStatus.HELD)).containsExactly(seat);
    }

    @Test
    @DisplayName("수량형의 마지막 1석에 10명이 동시에 요청하면 한 명만 잡는다")
    void oneWinnerForLastPlace() throws Exception {
        assertThat(holding().holdQuantity(evening, standing, 4)).isTrue();

        List<Boolean> results = race(10, index -> tx -> new SeatHoldingPersistenceAdapter(tx).holdQuantity(evening, standing, 1));

        assertThat(results).filteredOn(Boolean::booleanValue).hasSize(1);
        assertThat(standingStock().heldCount()).isEqualTo(5);
        assertThat(standingStock().remaining()).isZero();
    }

    @Test
    @DisplayName("조기예매 30장에 40명이 동시에 요청하면 사용 수는 정확히 30이다")
    void earlyBirdNeverExceedsQuantity() throws Exception {
        long earlyBird = dsl.insertInto(EARLY_BIRD)
                .set(EARLY_BIRD.EVENT_ID, play)
                .set(EARLY_BIRD.DISCOUNT_KIND, "RATE")
                .set(EARLY_BIRD.DISCOUNT_VALUE, 30L)
                .set(EARLY_BIRD.STARTS_AT, OffsetDateTime.parse("2026-02-01T00:00:00Z"))
                .set(EARLY_BIRD.ENDS_AT, OffsetDateTime.parse("2026-03-01T00:00:00Z"))
                .set(EARLY_BIRD.QUANTITY, 30)
                .set(EARLY_BIRD.HIGHEST_URGENCY_REACHED, "NONE")
                .set(EARLY_BIRD.SINGLE_SESSION_EXCLUDED, false)
                .returningResult(EARLY_BIRD.ID)
                .fetchSingle()
                .value1();

        List<Boolean> results = race(40, index -> tx -> new EarlyBirdPersistenceAdapter(tx).claim(earlyBird, 1, EarlyBirdUrgency.ALMOST_GONE));

        assertThat(results).filteredOn(Boolean::booleanValue).hasSize(30);
        assertThat(new EarlyBirdPersistenceAdapter(dsl).findByEventId(play).all()).singleElement()
                .satisfies(saved -> {
                    assertThat(saved.claimedCount()).isEqualTo(30);
                    assertThat(saved.highestUrgencyReached()).isEqualTo(EarlyBirdUrgency.ALMOST_GONE);
                });
    }

    @Test
    @DisplayName("좌석 4개 중 1개를 뺏기면 나머지 3개도 잡지 않고, 뺏긴 좌석만 알려 준다")
    void allOrNothing() {
        long taken = seats.get(2);
        holding().holdSeats(evening, Set.of(taken), holds.get(0));

        List<SeatStock> lost = holding().holdSeats(evening, Set.copyOf(seats.subList(0, 4)), holds.get(1));

        assertThat(lost).extracting(SeatStock::seatId).containsExactly(taken);
        assertThat(seatStatuses(SeatSaleStatus.HELD)).containsExactly(taken);
        assertThat(holding().releaseSeats(holds.get(1))).isZero();
    }

    @Test
    @DisplayName("좌석 여러 개를 서로 엇갈려 고른 요청들이 교착하지 않는다 — 겹친 요청은 하나만 이긴다")
    void overlappingSelectionsDoNotDeadlock() throws Exception {
        List<List<SeatStock>> results = race(16, index -> tx -> {
            Set<Long> selection = index % 2 == 0 ? Set.copyOf(seats.subList(0, 5)) : Set.copyOf(seats.subList(3, 8));
            return new SeatHoldingPersistenceAdapter(tx).holdSeats(evening, selection, holds.get(index));
        });

        assertThat(results).filteredOn(List::isEmpty).hasSize(1);
        assertThat(seatStatuses(SeatSaleStatus.HELD)).hasSize(5);
    }

    @Test
    @DisplayName("이미 잡은 좌석을 다시 잡으면 그대로 두고 성공으로 본다")
    void holdingAgainIsIdempotent() {
        holding().holdSeats(evening, Set.of(seats.get(0)), holds.get(0));

        assertThat(holding().holdSeats(evening, Set.of(seats.get(0), seats.get(1)), holds.get(0))).isEmpty();
        assertThat(seatStatuses(SeatSaleStatus.HELD)).containsExactly(seats.get(0), seats.get(1));
    }

    @Test
    @DisplayName("재고가 없는 좌석이 섞이면 예외이고 하나도 잡지 않는다")
    void unknownSeat() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> holding().holdSeats(evening, Set.of(seats.getFirst(), 999_999L), holds.get(0)));
        assertThat(seatStatuses(SeatSaleStatus.HELD)).isEmpty();
    }

    @Test
    @DisplayName("푸는 것과 파는 것은 자기가 잡은 자리만 된다")
    void releaseAndSellOwnSeatsOnly() {
        long first = seats.get(0);
        long second = seats.get(1);
        holding().holdSeats(evening, Set.of(first, second), holds.get(0));
        long ticketId = ticketFor(first);

        assertThat(holding().releaseSeat(evening, first, holds.get(1))).isFalse();
        assertThat(holding().sellSeat(evening, first, holds.get(1), ticketId)).isFalse();
        assertThat(holding().sellSeat(evening, first, holds.get(0), ticketId)).isTrue();
        assertThat(holding().releaseSeats(holds.get(0))).isEqualTo(1);
        assertThat(seatStatuses(SeatSaleStatus.SOLD)).containsExactly(first);
        assertThat(seatStatuses(SeatSaleStatus.HELD)).isEmpty();
    }

    @Test
    @DisplayName("수량형은 관계자 몫을 뺀 잔여까지만 잡고, 잡은 수보다 많이 풀거나 팔지 못한다")
    void quantityRespectsStaffShare() {
        dsl.execute("UPDATE quantity_zone_stock SET staff_reserved_count = 2");

        assertThat(holding().holdQuantity(evening, standing, 4)).isFalse();
        assertThat(holding().holdQuantity(evening, standing, 3)).isTrue();
        assertThat(holding().releaseQuantity(evening, standing, 4)).isFalse();
        assertThat(holding().sellQuantity(evening, standing, 2)).isTrue();
        assertThat(holding().releaseQuantity(evening, standing, 1)).isTrue();
        assertThat(standingStock()).satisfies(stock -> {
            assertThat(stock.soldCount()).isEqualTo(2);
            assertThat(stock.heldCount()).isZero();
            assertThat(stock.remaining()).isEqualTo(1);
        });
    }

    private long ticketFor(long seatId) {
        long seatZone = new FloorPlanPersistenceAdapter(dsl).findByEventId(play).zones().getFirst().id().orElseThrow();
        SessionPrice price = new SessionPrice(Money.of(50_000));
        Ticket ticket = Ticket.issueForBooking(1, TicketParentNumber.of("T7K2M9Q4"), 1, seatZone, OptionalLong.of(seatId),
                List.of(TicketSession.purchased(evening, price)), new TicketPrice(price.amount(), DiscountKind.NONE, Money.ZERO),
                new QrKey("a".repeat(QrKey.LENGTH)));
        return new TicketPersistenceAdapter(dsl).addAll(play, List.of(ticket)).getFirst().id().orElseThrow();
    }

    private static SeatHoldingPersistenceAdapter holding() {
        return new SeatHoldingPersistenceAdapter(dsl);
    }

    private QuantityZoneStock standingStock() {
        return new InventoryPersistenceAdapter(dsl).findBySessionId(evening).quantityZone(standing);
    }

    private List<Long> seatStatuses(SeatSaleStatus status) {
        return dsl.select(SEAT_STOCK.SEAT_ID).from(SEAT_STOCK).where(SEAT_STOCK.STATUS.eq(status.name())).orderBy(SEAT_STOCK.SEAT_ID)
                .fetch(SEAT_STOCK.SEAT_ID);
    }

    private static CloseableDSLContext connect() {
        return DSL.using(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
    }

    /** 요청마다 연결을 먼저 열고 모두 출발선에 선 뒤 함께 시작한다. */
    private static <T> List<T> race(int contenders, IntFunction<InTransaction<T>> request) throws Exception {
        CyclicBarrier startLine = new CyclicBarrier(contenders);
        ExecutorService executor = Executors.newFixedThreadPool(contenders);
        try {
            List<Future<T>> futures = new ArrayList<>();
            for (int index = 0; index < contenders; index++) {
                InTransaction<T> action = request.apply(index);
                futures.add(executor.submit(() -> {
                    try (CloseableDSLContext connection = connect()) {
                        connection.selectOne().execute();
                        startLine.await(30, TimeUnit.SECONDS);
                        return connection.transactionResult(configuration -> action.run(configuration.dsl()));
                    }
                }));
            }
            List<T> results = new ArrayList<>();
            for (Future<T> future : futures) {
                results.add(future.get(60, TimeUnit.SECONDS));
            }
            return results;
        } finally {
            executor.shutdownNow();
        }
    }

    private interface InTransaction<T> {
        T run(DSLContext tx);
    }
}
