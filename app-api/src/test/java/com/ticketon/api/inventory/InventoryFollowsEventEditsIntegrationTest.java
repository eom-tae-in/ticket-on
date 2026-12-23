package com.ticketon.api.inventory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import com.ticketon.application.event.port.in.AddSeatBlockCommand;
import com.ticketon.application.event.port.in.AddSeatBlockUseCase;
import com.ticketon.application.event.port.in.AddTimedSessionCommand;
import com.ticketon.application.event.port.in.AddTimedSessionUseCase;
import com.ticketon.application.event.port.in.AddZoneCommand;
import com.ticketon.application.event.port.in.AddZoneUseCase;
import com.ticketon.application.event.port.in.ChangeZoneCommand;
import com.ticketon.application.event.port.in.ChangeZoneUseCase;
import com.ticketon.application.event.port.in.ChooseSessionModeCommand;
import com.ticketon.application.event.port.in.ChooseSessionModeUseCase;
import com.ticketon.application.event.port.in.CreateEventCommand;
import com.ticketon.application.event.port.in.CreateEventUseCase;
import com.ticketon.application.event.port.in.EventBasicInformationItems;
import com.ticketon.application.event.port.in.RemoveSeatBlockCommand;
import com.ticketon.application.event.port.in.RemoveSeatBlockUseCase;
import com.ticketon.application.event.port.in.RemoveSessionCommand;
import com.ticketon.application.event.port.in.RemoveSessionUseCase;
import com.ticketon.application.event.port.in.RemoveZoneCommand;
import com.ticketon.application.event.port.in.RemoveZoneUseCase;
import com.ticketon.application.organizer.port.in.ActingStaff;
import com.ticketon.domain.account.AccountKind;
import com.ticketon.domain.account.AccountRef;
import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.event.BlockAngle;
import com.ticketon.domain.event.BlockName;
import com.ticketon.domain.event.BlockSize;
import com.ticketon.domain.event.CanvasPoint;
import com.ticketon.domain.event.EventTitle;
import com.ticketon.domain.event.EventType;
import com.ticketon.domain.event.SessionMode;
import com.ticketon.domain.event.TimedSessionTime;
import com.ticketon.domain.event.Venue;
import com.ticketon.domain.event.ZoneBasePrice;
import com.ticketon.domain.event.ZoneCapacity;
import com.ticketon.domain.event.ZoneColor;
import com.ticketon.domain.event.ZoneKind;
import com.ticketon.domain.event.ZoneName;
import com.ticketon.domain.event.ZoneSettings;
import com.ticketon.domain.inventory.InventoryErrorCode;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * 진짜 PostgreSQL에서 행사 편집(회차 · 블록 · 구역)과 재고가 한 트랜잭션으로 움직이는지 본다 — 어느 쪽을 먼저 만들어도 같은 재고가 되고, 선점이 걸린
 * 것을 지우면 편집까지 되돌려진다. 극단 새벽(docs/15 박정훈)의 연극. Docker가 없는 환경에서는 건너뛴다.
 */
@SpringBootTest
@Testcontainers(disabledWithoutDocker = true)
@DisplayName("회차 · 좌석 · 구역 변화를 따라가는 재고 (진짜 PostgreSQL)")
class InventoryFollowsEventEditsIntegrationTest {

    @Container
    @ServiceConnection
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private CreateEventUseCase createEventUseCase;
    @Autowired
    private ChooseSessionModeUseCase chooseSessionModeUseCase;
    @Autowired
    private AddTimedSessionUseCase addTimedSessionUseCase;
    @Autowired
    private RemoveSessionUseCase removeSessionUseCase;
    @Autowired
    private AddSeatBlockUseCase addSeatBlockUseCase;
    @Autowired
    private RemoveSeatBlockUseCase removeSeatBlockUseCase;
    @Autowired
    private AddZoneUseCase addZoneUseCase;
    @Autowired
    private ChangeZoneUseCase changeZoneUseCase;
    @Autowired
    private RemoveZoneUseCase removeZoneUseCase;

    private ActingStaff junghoon;
    private long play;

    @BeforeEach
    void createPlay() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        Long staff = jdbcTemplate.queryForObject("""
                INSERT INTO staff_account (status, name, nickname, email, email_lowercase, password_hash, signed_up_at, email_verified_at)
                VALUES ('ACTIVE', '박정훈', ?, ?, ?, '{test}hashed-password', now() - interval '30 days', now() - interval '30 days')
                RETURNING id""", Long.class, "정훈" + suffix, suffix + "@example.com", suffix + "@example.com");
        Long organizer = jdbcTemplate.queryForObject("INSERT INTO organizer (name, status) VALUES (?, 'ACTIVE') RETURNING id", Long.class,
                "극단 새벽 " + suffix);
        jdbcTemplate.update("""
                INSERT INTO staff_membership (organizer_id, staff_account_id, role, started_at)
                VALUES (?, ?, 'OWNER', now() - interval '10 days')""", organizer, staff);
        junghoon = new ActingStaff(AccountRef.of(AccountKind.STAFF, staff), organizer);
        play = createEventUseCase.create(new CreateEventCommand(junghoon, new EventBasicInformationItems(EventTitle.of("새벽의 끝"),
                EventType.PERFORMANCE, "연극", null, "극단 새벽의 신작입니다.", new Venue("새벽 소극장", "서울특별시 종로구 대학로 1"), null, null, null)))
                .eventId();
        chooseSessionModeUseCase.choose(new ChooseSessionModeCommand(junghoon, play, SessionMode.TIMED, null));
    }

    @Test
    @DisplayName("회차를 먼저 만들고 좌석을 얹어도, 좌석을 먼저 얹고 회차를 만들어도 회차마다 좌석 수만큼 빈자리와 정원이 생긴다")
    void eitherOrder() {
        long before = addSession(14);
        addBlock("1층", 2, 3);
        addStanding(50);
        long after = addSession(15);

        assertThat(seatStock(before)).isEqualTo(6);
        assertThat(seatStock(after)).isEqualTo(6);
        assertThat(capacities()).containsExactly(50, 50);
    }

    @Test
    @DisplayName("회차 · 블록 · 수량형 구역을 지우면 그 재고만 사라지고, 정원을 바꾸면 모든 회차가 따라간다")
    void removals() {
        long first = addSession(14);
        long second = addSession(15);
        long block = addBlock("1층", 2, 3);
        addBlock("2층", 1, 4);
        long standing = addStanding(50);

        changeZoneUseCase.change(new ChangeZoneCommand(junghoon, play, standing, standing(40)));
        assertThat(capacities()).containsExactly(40, 40);

        removeSeatBlockUseCase.remove(new RemoveSeatBlockCommand(junghoon, play, block));
        assertThat(seatStock(first)).isEqualTo(4);

        removeSessionUseCase.remove(new RemoveSessionCommand(junghoon, play, first));
        assertThat(seatStock(first)).isZero();
        assertThat(seatStock(second)).isEqualTo(4);

        removeZoneUseCase.remove(new RemoveZoneCommand(junghoon, play, standing));
        assertThat(capacities()).isEmpty();
    }

    @Test
    @DisplayName("선점이 걸린 회차 · 블록 · 구역은 지우지 못하고 도면도 그대로 남는다")
    void takenStockBlocksRemoval() {
        long session = addSession(14);
        long block = addBlock("1층", 1, 2);
        long standing = addStanding(50);
        jdbcTemplate.update("UPDATE seat_stock SET status = 'HELD', hold_id = ? WHERE session_id = ? AND seat_id = "
                + "(SELECT min(seat_id) FROM seat_stock WHERE session_id = ?)", addHold(), session, session);
        jdbcTemplate.update("UPDATE quantity_zone_stock SET held_count = 1 WHERE zone_id = ?", standing);

        assertBlocked(InventoryErrorCode.TAKEN_INVENTORY_NOT_REMOVABLE,
                () -> removeSessionUseCase.remove(new RemoveSessionCommand(junghoon, play, session)));
        assertBlocked(InventoryErrorCode.TAKEN_INVENTORY_NOT_REMOVABLE,
                () -> removeSeatBlockUseCase.remove(new RemoveSeatBlockCommand(junghoon, play, block)));
        assertBlocked(InventoryErrorCode.TAKEN_INVENTORY_NOT_REMOVABLE,
                () -> removeZoneUseCase.remove(new RemoveZoneCommand(junghoon, play, standing)));

        assertThat(count("SELECT count(*) FROM event_session WHERE id = ? AND deleted_at IS NULL", session)).isEqualTo(1);
        assertThat(count("SELECT count(*) FROM event_block WHERE id = ? AND deleted_at IS NULL", block)).isEqualTo(1);
        assertThat(count("SELECT count(*) FROM event_zone WHERE id = ? AND deleted_at IS NULL", standing)).isEqualTo(1);
    }

    @Test
    @DisplayName("정원을 관계자 확보 수보다 적게 줄이면 막히고 구역의 정원도 되돌려진다")
    void capacityBelowTaken() {
        addSession(14);
        long standing = addStanding(50);
        jdbcTemplate.update("UPDATE quantity_zone_stock SET staff_reserved_count = 20 WHERE zone_id = ?", standing);

        assertBlocked(InventoryErrorCode.CAPACITY_BELOW_TAKEN,
                () -> changeZoneUseCase.change(new ChangeZoneCommand(junghoon, play, standing, standing(10))));

        assertThat(capacities()).containsExactly(50);
        assertThat(count("SELECT capacity FROM event_zone WHERE id = ?", standing)).isEqualTo(50);
    }

    private static void assertBlocked(InventoryErrorCode expected, ThrowingCallable edit) {
        assertThatExceptionOfType(RuleViolationException.class).isThrownBy(edit)
                .satisfies(exception -> assertThat(exception.errorCode()).isEqualTo(expected));
    }

    private long addHold() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        Long audience = jdbcTemplate.queryForObject("""
                INSERT INTO audience_account (status, name, birth_date, email, email_lowercase, phone_number, password_hash, signed_up_at,
                    email_verified_at)
                VALUES ('ACTIVE', '김서연', '1999-05-01', ?, ?, '01012345678', '{test}hashed-password', now(), now())
                RETURNING id""", Long.class, suffix + "@example.com", suffix + "@example.com");
        Long hold = jdbcTemplate.queryForObject("""
                INSERT INTO seat_hold (event_id, audience_account_id, status, timer_stage, expires_at)
                VALUES (?, ?, 'ACTIVE', 'SEAT_SELECTION', now() + interval '10 minutes')
                RETURNING id""", Long.class, play, audience);
        assertThat(hold).isNotNull();
        return hold;
    }

    private long addSession(int dayOfMarch) {
        LocalDate date = LocalDate.of(2099, 3, dayOfMarch);
        addTimedSessionUseCase.add(new AddTimedSessionCommand(junghoon, play, date, TimedSessionTime.startingAt(LocalTime.of(19, 0))));
        return count("SELECT max(id) FROM event_session WHERE event_id = ?", play);
    }

    private long addBlock(String name, int rows, int columns) {
        return addSeatBlockUseCase.add(new AddSeatBlockCommand(junghoon, play, BlockName.of(name), BlockSize.of(rows, columns),
                CanvasPoint.ORIGIN, BlockAngle.NONE)).blockId();
    }

    private long addStanding(int capacity) {
        return addZoneUseCase.add(new AddZoneCommand(junghoon, play, ZoneKind.QUANTITY, standing(capacity))).zoneId();
    }

    private static ZoneSettings standing(int capacity) {
        return ZoneSettings.quantity(ZoneName.of("스탠딩A"), ZoneColor.of("#30A46C"), ZoneBasePrice.of(35_000), ZoneCapacity.of(capacity));
    }

    private long seatStock(long sessionId) {
        return count("SELECT count(*) FROM seat_stock WHERE session_id = ? AND status = 'AVAILABLE'", sessionId);
    }

    private List<Integer> capacities() {
        return jdbcTemplate.queryForList("SELECT capacity FROM quantity_zone_stock WHERE event_id = ? ORDER BY session_id", Integer.class,
                play);
    }

    private long count(String sql, long id) {
        Long count = jdbcTemplate.queryForObject(sql, Long.class, id);
        assertThat(count).isNotNull();
        return count;
    }
}
