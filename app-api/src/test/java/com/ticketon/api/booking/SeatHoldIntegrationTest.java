package com.ticketon.api.booking;

import static org.assertj.core.api.Assertions.assertThat;

import com.ticketon.api.security.CsrfTokenResponse;
import com.ticketon.api.security.LoginArea;
import com.ticketon.application.account.port.out.PasswordHashPort;
import com.ticketon.domain.account.NewPassword;
import java.net.CookieManager;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadLocalRandom;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * 서버 전체를 진짜 PostgreSQL로 띄우고 실제 HTTP 요청으로 좌석 · 매수 선택을 돌린다(#71 · #72 완료 조건). 극단 새벽(docs/15 박정훈)의 연극 — 이틀 저녁 회차, R석 2열 4번
 * 여덟 자리와 스탠딩 세 자리. 관객은 김서연과 친구들이다. Docker가 없는 환경에서는 건너뛴다.
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@Testcontainers(disabledWithoutDocker = true)
@DisplayName("좌석 선점 — 좌석 · 매수 선택 (진짜 PostgreSQL · 실제 서버)")
class SeatHoldIntegrationTest {

    private static final String PASSWORD = "saebyeok1234!";

    @Container
    @ServiceConnection
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    @Autowired
    private JsonMapper jsonMapper;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private PasswordHashPort passwordHashPort;
    @LocalServerPort
    private int port;

    private final List<Browser> browsers = new ArrayList<>();
    private Browser junghoon;
    private String eventPath;
    private long eventId;
    private String publicAddress;
    private long saturday;
    private long sunday;
    private long reserved;
    private long standing;
    private List<Long> seats;

    @BeforeEach
    void createPlay() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String email = "junghoon-" + suffix + "@example.com";
        Long staff = jdbcTemplate.queryForObject("""
                INSERT INTO staff_account (status, name, nickname, email, email_lowercase, password_hash, signed_up_at, email_verified_at)
                VALUES ('ACTIVE', '박정훈', ?, ?, ?, ?, now() - interval '30 days', now() - interval '30 days')
                RETURNING id""", Long.class, "정훈" + suffix, email, email, passwordHash());
        Long organizer = jdbcTemplate.queryForObject("INSERT INTO organizer (name, status) VALUES (?, 'ACTIVE') RETURNING id", Long.class,
                "극단 새벽 " + suffix);
        jdbcTemplate.update("""
                INSERT INTO staff_membership (organizer_id, staff_account_id, role, started_at)
                VALUES (?, ?, 'OWNER', now() - interval '30 days')""", organizer, staff);
        junghoon = new Browser();
        junghoon.send("POST", "/api/auth/staff/login", Map.of("email", email, "password", PASSWORD), 200);
        String events = "/api/organizer/organizers/" + organizer + "/events";
        eventId = junghoon.send("POST", events, Map.of("title", "새벽의 끝", "type", "PERFORMANCE", "categoryName", "연극",
                "introduction", "극단 새벽의 신작입니다.", "venueName", "새벽 소극장", "venueAddress", "서울특별시 종로구 대학로 1"), 201)
                .get("eventId").asLong();
        eventPath = events + "/" + eventId;
        jdbcTemplate.update("UPDATE event SET poster_file_key = ? WHERE id = ?", UUID.randomUUID().toString().replace("-", "") + ".jpg", eventId);
        junghoon.send("PUT", eventPath + "/schedule/session-mode", Map.of("sessionMode", "TIMED"), 200);
        junghoon.send("POST", eventPath + "/schedule/sessions", Map.of("date", "2027-05-08", "startTime", "19:00", "endTime", "21:00"), 201);
        junghoon.send("POST", eventPath + "/schedule/sessions", Map.of("date", "2027-05-09", "startTime", "19:00", "endTime", "21:00"), 201);
        List<Long> sessions = jdbcTemplate.queryForList("SELECT id FROM event_session WHERE event_id = ? ORDER BY id", Long.class, eventId);
        saturday = sessions.get(0);
        sunday = sessions.get(1);
        reserved = junghoon.send("POST", eventPath + "/zones", Map.of("kind", "DESIGNATED", "name", "R석", "color", "#FFAA00", "basePrice", 50_000),
                201).get("zoneId").asLong();
        standing = junghoon.send("POST", eventPath + "/zones", Map.of("kind", "QUANTITY", "name", "스탠딩", "color", "#30A46C", "basePrice", 30_000,
                "capacity", 3), 201).get("zoneId").asLong();
        junghoon.send("POST", eventPath + "/blocks", Map.of("name", "1층", "rows", 2, "columns", 4), 201);
        seats = jdbcTemplate.queryForList("SELECT id FROM event_seat WHERE event_id = ? ORDER BY id", Long.class, eventId);
        junghoon.send("PUT", eventPath + "/seats/zone", Map.of("seatIds", seats, "zoneId", reserved), 200);
        publicAddress = jdbcTemplate.queryForObject("SELECT public_address FROM event WHERE id = ?", String.class, eventId);
    }

    @AfterEach
    void closeBrowsers() {
        browsers.forEach(browser -> browser.client.close());
    }

    @Test
    @DisplayName("두 관객이 같은 좌석을 동시에 누르면 한 명만 잡고, 진 쪽은 방금 다른 분이 선택했다는 답과 회색 좌석을 받는다")
    void sameSeatAtOnce() throws Exception {
        openSales();
        Browser seoyeon = audience();
        Browser friend = audience();
        long seoyeonHold = start(seoyeon, saturday).get("holdId").asLong();
        long friendHold = start(friend, saturday).get("holdId").asLong();

        for (long seat : seats.subList(0, 4)) {
            List<HttpResponse<String>> answers = atOnce(
                    () -> seoyeon.exchange("PUT", seatPath(seoyeonHold, seat), null),
                    () -> friend.exchange("PUT", seatPath(friendHold, seat), null));

            assertThat(answers).extracting(HttpResponse::statusCode).containsExactlyInAnyOrder(200, 409);
            HttpResponse<String> lost = answers.stream().filter(answer -> answer.statusCode() == 409).findFirst().orElseThrow();
            assertThat(jsonMapper.readTree(lost.body()).get("code").asString()).isEqualTo("SEAT_ALREADY_TAKEN");
            assertThat(jsonMapper.readTree(lost.body()).get("message").asString()).isEqualTo("방금 다른 분이 선택했습니다");
            boolean seoyeonLost = answers.getFirst().statusCode() == 409;
            assertThat(stateOf(seoyeon, seoyeonHold, seat)).isEqualTo(seoyeonLost ? "UNAVAILABLE" : "MINE");
            assertThat(stateOf(friend, friendHold, seat)).isEqualTo(seoyeonLost ? "MINE" : "UNAVAILABLE");
        }
        assertThat(heldSeats()).isEqualTo(4);
        assertThat(count("SELECT count(*) FROM seat_hold_ticket WHERE event_id = ?")).isEqualTo(4);
    }

    @Test
    @DisplayName("네 자리를 고른 뒤 다섯째 자리는 막히고, 하나를 놓으면 다시 고를 수 있다")
    void fifthSeat() throws Exception {
        openSales();
        Browser seoyeon = audience();
        long hold = start(seoyeon, saturday).get("holdId").asLong();
        for (long seat : seats.subList(0, 4)) {
            seoyeon.send("PUT", seatPath(hold, seat), null, 200);
        }

        assertThat(seoyeon.send("PUT", seatPath(hold, seats.get(4)), null, 409).get("code").asString())
                .isEqualTo("SEATS_PER_SELECTION_EXCEEDED");
        assertThat(heldSeats()).isEqualTo(4);

        assertThat(seoyeon.send("DELETE", seatPath(hold, seats.getFirst()), null, 200).get("totalPrice").asLong()).isEqualTo(150_000);
        JsonNode chosen = seoyeon.send("PUT", seatPath(hold, seats.get(4)), null, 200);

        assertThat(chosen.get("tickets")).hasSize(4);
        assertThat(chosen.get("totalPrice").asLong()).isEqualTo(200_000);
        assertThat(chosen.get("secondsLeft").asLong()).isBetween(500L, 600L);
        assertThat(heldSeats()).isEqualTo(4);
        assertThat(seoyeon.send("PUT", seatPath(hold, seats.get(4)), null, 200).get("tickets")).hasSize(4);
    }

    @Test
    @DisplayName("세 자리 남은 수량형 구역에서 4매는 막히고 3매는 된다. 좌석과 수량형은 섞지 않는다")
    void quantityWithinRemaining() throws Exception {
        openSales();
        Browser seoyeon = audience();
        long hold = start(seoyeon, saturday).get("holdId").asLong();

        assertThat(chooseStanding(seoyeon, hold, 4, 409).get("code").asString()).isEqualTo("REMAINING_NOT_ENOUGH");
        assertThat(heldCount(saturday)).isZero();
        assertThat(chooseStanding(seoyeon, hold, 3, 200).get("totalPrice").asLong()).isEqualTo(90_000);
        assertThat(heldCount(saturday)).isEqualTo(3);
        assertThat(seoyeon.send("PUT", seatPath(hold, seats.getFirst()), null, 409).get("code").asString())
                .isEqualTo("SEATS_AND_QUANTITY_NOT_MIXED");
        assertThat(heldSeats()).isZero();
        assertThat(chooseStanding(seoyeon, hold, 1, 200).get("tickets")).hasSize(1);
        assertThat(heldCount(saturday)).isEqualTo(1);
        assertThat(chooseStanding(seoyeon, hold, 0, 200).get("tickets")).isEmpty();
        assertThat(heldCount(saturday)).isZero();

        seoyeon.send("PUT", seatPath(hold, seats.getFirst()), null, 200);
        assertThat(chooseStanding(seoyeon, hold, 1, 409).get("code").asString()).isEqualTo("SEATS_AND_QUANTITY_NOT_MIXED");
        assertThat(heldSeats()).isEqualTo(1);
        assertThat(seoyeon.send("PUT", "/api/audience/seat-holds/" + hold + "/quantity", Map.of("zoneId", reserved, "count", 1), 404)
                .get("code").asString()).isEqualTo("INVENTORY_ZONE_NOT_FOUND");
    }

    @Test
    @DisplayName("판매 전이거나 중단한 행사에서는 새로 고를 수 없고, 고르는 사이 중단돼도 더 담지 못한다")
    void notOnSale() throws Exception {
        Browser seoyeon = audience();
        assertThat(seoyeon.send("POST", holdsPath(), Map.of("sessionIds", List.of(saturday)), 409).get("code").asString())
                .isEqualTo("BOOKING_NOT_OPEN");
        openSales();
        long hold = start(seoyeon, saturday).get("holdId").asLong();
        junghoon.send("POST", eventPath + "/sales/pause", Map.of(), 200);

        assertThat(seoyeon.send("PUT", seatPath(hold, seats.getFirst()), null, 409).get("code").asString()).isEqualTo("SALES_PAUSED");
        assertThat(audience().send("POST", holdsPath(), Map.of("sessionIds", List.of(saturday)), 409).get("code").asString())
                .isEqualTo("SALES_PAUSED");
        assertThat(heldSeats()).isZero();
        assertThat(seoyeon.send("POST", "/api/audience/events/" + "x".repeat(32) + "/seat-holds", Map.of("sessionIds", List.of(saturday)), 404)
                .get("code").asString()).isEqualTo("EVENT_NOT_FOUND");
    }

    @Test
    @DisplayName("같은 회차로 다시 들어오면 고른 좌석과 남은 시간이 이어지고, 다른 회차를 고르면 앞의 좌석이 풀린다")
    void resumesOrReplaces() throws Exception {
        openSales();
        Browser seoyeon = audience();
        JsonNode first = start(seoyeon, saturday);
        long hold = first.get("holdId").asLong();
        seoyeon.send("PUT", seatPath(hold, seats.getFirst()), null, 200);
        jdbcTemplate.update("UPDATE seat_hold SET expires_at = now() + interval '3 minutes' WHERE id = ?", hold);

        JsonNode resumed = start(seoyeon, saturday);

        assertThat(resumed.get("holdId").asLong()).isEqualTo(hold);
        assertThat(resumed.get("tickets")).hasSize(1);
        assertThat(resumed.get("secondsLeft").asLong()).isBetween(100L, 180L);

        long other = start(seoyeon, sunday).get("holdId").asLong();

        assertThat(other).isNotEqualTo(hold);
        assertThat(heldSeats()).isZero();
        assertThat(seoyeon.send("GET", "/api/audience/seat-holds/" + hold, null, 409).get("code").asString()).isEqualTo("SEAT_HOLD_REPLACED");
        assertThat(audience().send("GET", "/api/audience/seat-holds/" + other, null, 404).get("code").asString())
                .isEqualTo("SEAT_HOLD_NOT_FOUND");
    }

    @Test
    @DisplayName("한 관객이 두 창에서 동시에 들어와도 선점은 하나다")
    void twoTabs() throws Exception {
        openSales();
        Browser seoyeon = audience();
        seoyeon.csrfToken(holdsPath());

        List<HttpResponse<String>> answers = atOnce(
                () -> seoyeon.exchange("POST", holdsPath(), Map.of("sessionIds", List.of(saturday))),
                () -> seoyeon.exchange("POST", holdsPath(), Map.of("sessionIds", List.of(saturday))));

        assertThat(answers).extracting(HttpResponse::statusCode).containsOnly(200);
        assertThat(count("SELECT count(*) FROM seat_hold WHERE event_id = ?")).isEqualTo(1);
    }

    @Test
    @DisplayName("조기예매가 한 자리 남았으면 첫 자리는 할인가, 둘째 자리는 정가다. 할인 자리를 놓으면 몫을 남은 자리가 이어받고 사용 수는 줄지 않는다")
    void earlyBirdShare() throws Exception {
        addEarlyBirdOfOne();
        openSales();
        Browser seoyeon = audience();
        long hold = start(seoyeon, saturday).get("holdId").asLong();
        assertThat(seoyeon.send("GET", selectionPath(hold), null, 200).get("zones").get(0).get("currentPrice").asLong()).isEqualTo(35_000);

        seoyeon.send("PUT", seatPath(hold, seats.get(0)), null, 200);
        JsonNode two = seoyeon.send("PUT", seatPath(hold, seats.get(1)), null, 200);

        assertThat(two.get("tickets")).extracting(ticket -> ticket.get("price").asLong()).containsExactly(35_000L, 50_000L);
        assertThat(two.get("awaitsRegularPriceConfirmation").asBoolean()).isTrue();
        assertThat(count("SELECT claimed_count FROM early_bird WHERE event_id = ?")).isEqualTo(1);

        JsonNode one = seoyeon.send("DELETE", seatPath(hold, seats.get(0)), null, 200);

        assertThat(one.get("totalPrice").asLong()).isEqualTo(35_000);
        assertThat(one.get("awaitsRegularPriceConfirmation").asBoolean()).isFalse();
        assertThat(count("SELECT claimed_count FROM early_bird WHERE event_id = ?")).isEqualTo(1);
    }

    @Test
    @DisplayName("방금 마감된 조기예매 — [계속]이면 정가로 확정돼 다음 좌석은 묻지 않고, [좌석 취소]면 묻던 좌석만 풀린다")
    void regularPriceAnswer() throws Exception {
        addEarlyBirdOfOne();
        openSales();
        Browser seoyeon = audience();
        long hold = start(seoyeon, saturday).get("holdId").asLong();
        seoyeon.send("PUT", seatPath(hold, seats.get(0)), null, 200);
        seoyeon.send("PUT", seatPath(hold, seats.get(1)), null, 200);

        JsonNode cancelled = seoyeon.send("POST", "/api/audience/seat-holds/" + hold + "/regular-price/cancel", null, 200);

        assertThat(cancelled.get("totalPrice").asLong()).isEqualTo(35_000);
        assertThat(cancelled.get("awaitsRegularPriceConfirmation").asBoolean()).isFalse();
        assertThat(heldSeats()).isEqualTo(1);

        seoyeon.send("PUT", seatPath(hold, seats.get(1)), null, 200);
        JsonNode confirmed = seoyeon.send("POST", "/api/audience/seat-holds/" + hold + "/regular-price/confirm", null, 200);
        assertThat(confirmed.get("totalPrice").asLong()).isEqualTo(85_000);
        assertThat(confirmed.get("awaitsRegularPriceConfirmation").asBoolean()).isFalse();
        assertThat(seoyeon.send("PUT", seatPath(hold, seats.get(2)), null, 200).get("awaitsRegularPriceConfirmation").asBoolean()).isFalse();
        assertThat(count("SELECT claimed_count FROM early_bird WHERE event_id = ?")).isEqualTo(1);
    }

    @Test
    @DisplayName("시간이 끝난 뒤의 요청은 시간 초과로 막히고, 정리 작업이 돌기 전이라도 다른 관객이 그 자리를 바로 잡는다")
    void expiredHold() throws Exception {
        openSales();
        Browser seoyeon = audience();
        long hold = start(seoyeon, saturday).get("holdId").asLong();
        seoyeon.send("PUT", seatPath(hold, seats.getFirst()), null, 200);
        jdbcTemplate.update("UPDATE seat_hold SET expires_at = now() - interval '1 second' WHERE id = ?", hold);

        for (String path : List.of("/seats/" + seats.get(1), "/seats/" + seats.getFirst())) {
            JsonNode refused = seoyeon.send("PUT", "/api/audience/seat-holds/" + hold + path, null, 409);
            assertThat(refused.get("code").asString()).isEqualTo("SEAT_HOLD_EXPIRED");
            assertThat(refused.get("message").asString()).isEqualTo("시간이 초과되어 좌석이 해제되었습니다");
        }
        Browser friend = audience();
        long friendHold = start(friend, saturday).get("holdId").asLong();
        assertThat(friend.send("PUT", seatPath(friendHold, seats.getFirst()), null, 200).get("tickets")).hasSize(1);
        assertThat(seoyeon.send("GET", "/api/audience/seat-holds/" + hold, null, 409).get("code").asString()).isEqualTo("SEAT_HOLD_EXPIRED");
        assertThat(start(seoyeon, saturday).get("tickets")).isEmpty();
    }

    @Test
    @DisplayName("결제창을 연 관객의 자리는 시간이 지났어도 다른 관객이 잡지 못한다")
    void paymentKeepsSeat() throws Exception {
        openSales();
        Browser seoyeon = audience();
        long hold = start(seoyeon, saturday).get("holdId").asLong();
        chooseStanding(seoyeon, hold, 3, 200);
        jdbcTemplate.update("UPDATE seat_hold SET timer_stage = 'PAYMENT', selection_time_left_millis = 1000, "
                + "expires_at = now() - interval '1 minute' WHERE id = ?", hold);
        Browser friend = audience();
        long friendHold = start(friend, saturday).get("holdId").asLong();

        assertThat(chooseStanding(friend, friendHold, 1, 409).get("code").asString()).isEqualTo("REMAINING_NOT_ENOUGH");

        jdbcTemplate.update("UPDATE seat_hold SET timer_stage = 'SEAT_SELECTION', selection_time_left_millis = NULL WHERE id = ?", hold);
        assertThat(chooseStanding(friend, friendHold, 1, 200).get("tickets")).hasSize(1);
        assertThat(heldCount(saturday)).isEqualTo(1);
    }

    @Test
    @DisplayName("묶음권은 고른 회차마다 자리를 잡고, 한 회차라도 모자라면 아무것도 잡지 않는다")
    void bundle() throws Exception {
        List<Long> dates = jdbcTemplate.queryForList("SELECT id FROM event_date WHERE event_id = ? ORDER BY id", Long.class, eventId);
        junghoon.send("POST", eventPath + "/bundle-products", Map.of("name", "2일권", "dateIds", dates, "zoneIds", List.of(standing),
                "discountRate", 10), 201);
        Long bundle = jdbcTemplate.queryForObject("SELECT id FROM bundle_product WHERE event_id = ?", Long.class, eventId);
        openSales();
        Browser seoyeon = audience();
        long hold = seoyeon.send("POST", holdsPath(), Map.of("sessionIds", List.of(sunday, saturday), "bundleProductId", bundle), 200)
                .get("holdId").asLong();

        assertThat(chooseStanding(seoyeon, hold, 2, 200).get("totalPrice").asLong()).isEqualTo(108_000);
        assertThat(heldCount(saturday)).isEqualTo(2);
        assertThat(heldCount(sunday)).isEqualTo(2);

        Browser friend = audience();
        long friendHold = friend.send("POST", holdsPath(), Map.of("sessionIds", List.of(saturday, sunday), "bundleProductId", bundle), 200)
                .get("holdId").asLong();
        JsonNode screen = friend.send("GET", selectionPath(friendHold), null, 200);
        assertThat(screen.get("blocks")).isEmpty();
        assertThat(screen.get("zones")).hasSize(1);
        assertThat(screen.get("zones").get(0).get("remaining").asInt()).isEqualTo(1);
        jdbcTemplate.update("UPDATE quantity_zone_stock SET held_count = 3 WHERE session_id = ?", sunday);

        assertThat(chooseStanding(friend, friendHold, 1, 409).get("code").asString()).isEqualTo("REMAINING_NOT_ENOUGH");
        assertThat(heldCount(saturday)).isEqualTo(2);
        seoyeon.send("POST", holdsPath(), Map.of("sessionIds", List.of(saturday, sunday)), 400);
    }

    @Test
    @DisplayName("선택 화면에는 구역 색 · 가격과 격자 자리만 있고 좌석 번호 표기와 블록 이름은 없다")
    void seatMapHidesNumbers() throws Exception {
        openSales();
        Browser seoyeon = audience();
        long hold = start(seoyeon, saturday).get("holdId").asLong();

        JsonNode screen = seoyeon.send("GET", selectionPath(hold), null, 200);

        assertThat(screen.get("zones")).extracting(zone -> zone.get("name").asString()).containsExactly("R석", "스탠딩");
        assertThat(screen.get("zones").get(0).get("remaining").isNull()).isTrue();
        assertThat(screen.get("zones").get(1).get("remaining").asInt()).isEqualTo(3);
        JsonNode block = screen.get("blocks").get(0);
        assertThat(block.has("name")).isFalse();
        assertThat(block.get("seats")).hasSize(8);
        assertThat(block.get("seats").get(0).propertyNames())
                .containsExactlyInAnyOrder("seatId", "gridRow", "gridColumn", "zoneId", "attribute", "state");
        assertThat(screen.toString()).doesNotContain("1층");
    }

    @Test
    @DisplayName("로그인하지 않은 사람과 운영진은 고를 수 없다")
    void audienceOnly() throws Exception {
        openSales();

        new Browser().send("POST", holdsPath(), Map.of("sessionIds", List.of(saturday)), 401);
        assertThat(junghoon.exchange("POST", holdsPath(), Map.of("sessionIds", List.of(saturday))).statusCode()).isIn(401, 403);
    }

    /** 30% 할인, 한 장. */
    private void addEarlyBirdOfOne() throws Exception {
        junghoon.send("POST", eventPath + "/early-birds", Map.of("discount", Map.of("method", "RATE", "value", 30),
                "period", Map.of("startsAt", "2026-01-01T00:00:00+09:00", "endsAt", "2027-05-01T00:00:00+09:00"), "quantity", 1,
                "singleSessionExcluded", false, "excludedZoneIds", List.of(), "excludedBundleProductIds", List.of()), 201);
    }

    private void openSales() throws Exception {
        assertThat(junghoon.send("POST", eventPath + "/sales-start", null, 200).get("status").asString()).isEqualTo("ON_SALE");
    }

    private JsonNode start(Browser audience, long sessionId) throws Exception {
        return audience.send("POST", holdsPath(), Map.of("sessionIds", List.of(sessionId)), 200);
    }

    private JsonNode chooseStanding(Browser audience, long holdId, int count, int expectedStatus) throws Exception {
        return audience.send("PUT", "/api/audience/seat-holds/" + holdId + "/quantity", Map.of("zoneId", standing, "count", count), expectedStatus);
    }

    private String stateOf(Browser audience, long holdId, long seatId) throws Exception {
        for (JsonNode seat : audience.send("GET", selectionPath(holdId), null, 200).get("blocks").get(0).get("seats")) {
            if (seat.get("seatId").asLong() == seatId) {
                return seat.get("state").asString();
            }
        }
        throw new AssertionError("선택 화면에 없는 좌석: " + seatId);
    }

    private String holdsPath() {
        return "/api/audience/events/" + publicAddress + "/seat-holds";
    }

    private static String seatPath(long holdId, long seatId) {
        return "/api/audience/seat-holds/" + holdId + "/seats/" + seatId;
    }

    private static String selectionPath(long holdId) {
        return "/api/audience/seat-holds/" + holdId + "/seat-selection";
    }

    private long heldSeats() {
        return count("SELECT count(*) FROM seat_stock WHERE event_id = ? AND status = 'HELD'");
    }

    private int heldCount(long sessionId) {
        Integer held = jdbcTemplate.queryForObject("SELECT held_count FROM quantity_zone_stock WHERE session_id = ? AND zone_id = ?", Integer.class,
                sessionId, standing);
        assertThat(held).isNotNull();
        return held;
    }

    private long count(String sql) {
        Long count = jdbcTemplate.queryForObject(sql, Long.class, eventId);
        assertThat(count).isNotNull();
        return count;
    }

    private String passwordHash() {
        return passwordHashPort.hash(new NewPassword(PASSWORD)).value();
    }

    /** 가입하고 로그인한 관객 한 명. */
    private Browser audience() throws Exception {
        String email = "seoyeon-" + UUID.randomUUID().toString().substring(0, 8) + "@example.com";
        String phone = "010%08d".formatted(ThreadLocalRandom.current().nextInt(100_000_000));
        jdbcTemplate.update("""
                INSERT INTO audience_account (status, name, birth_date, email, email_lowercase, phone_number, password_hash, signed_up_at,
                    email_verified_at)
                VALUES ('ACTIVE', '김서연', '1999-05-01', ?, ?, ?, ?, now(), now())""", email, email, phone, passwordHash());
        Browser browser = new Browser();
        browser.send("POST", "/api/auth/audience/login", new HashMap<>(Map.of("email", email, "password", PASSWORD)), 200);
        return browser;
    }

    /** 두 요청을 같은 순간에 보낸다. */
    private static List<HttpResponse<String>> atOnce(Callable<HttpResponse<String>> one, Callable<HttpResponse<String>> other) throws Exception {
        CyclicBarrier gate = new CyclicBarrier(2);
        try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
            List<Future<HttpResponse<String>>> answers = new ArrayList<>();
            for (Callable<HttpResponse<String>> request : List.of(one, other)) {
                answers.add(executor.submit(() -> {
                    gate.await();
                    return request.call();
                }));
            }
            return List.of(answers.get(0).get(), answers.get(1).get());
        }
    }

    /** 브라우저 하나 — 쿠키를 기억하고 바꾸는 요청에는 CSRF 토큰을 싣는다. */
    private final class Browser {

        private final HttpClient client = HttpClient.newBuilder().cookieHandler(new CookieManager()).build();

        private Browser() {
            browsers.add(this);
        }

        private JsonNode send(String method, String path, Object body, int expectedStatus) throws Exception {
            HttpResponse<String> response = exchange(method, path, body);
            assertThat(response.statusCode()).as(method + " " + path + " " + response.body()).isEqualTo(expectedStatus);
            return response.body().isEmpty() ? null : jsonMapper.readTree(response.body());
        }

        private HttpResponse<String> exchange(String method, String path, Object body) throws Exception {
            HttpRequest.Builder request = HttpRequest.newBuilder(uri(path)).header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                    .method(method, body == null ? HttpRequest.BodyPublishers.noBody()
                            : HttpRequest.BodyPublishers.ofString(jsonMapper.writeValueAsString(body), StandardCharsets.UTF_8));
            if (!method.equals("GET")) {
                request.header("X-CSRF-TOKEN", csrfToken(path));
            }
            return client.send(request.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        }

        private String csrfToken(String path) throws Exception {
            HttpResponse<String> response = client.send(HttpRequest.newBuilder(uri(LoginArea.ofPath(path).csrfTokenPath())).build(),
                    HttpResponse.BodyHandlers.ofString());
            return jsonMapper.readValue(response.body(), CsrfTokenResponse.class).token();
        }
    }

    private URI uri(String path) {
        return URI.create("http://localhost:" + port + path);
    }
}
