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
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.junit.jupiter.Testcontainers;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * 예매 흐름을 서버 전체와 진짜 PostgreSQL로 돌리는 테스트의 바탕. 극단 새벽(docs/15 박정훈)의 연극 — 이틀 저녁 회차, R석 2열 4번 여덟 자리와 스탠딩 세
 * 자리. 관객은 김서연과 친구들이다. PostgreSQL은 클래스마다 따로 띄운다.
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@Testcontainers(disabledWithoutDocker = true)
public abstract class SeatHoldTestSupport {

    protected static final String PASSWORD = "saebyeok1234!";

    @Autowired
    protected JsonMapper jsonMapper;
    @Autowired
    protected JdbcTemplate jdbcTemplate;
    @Autowired
    private PasswordHashPort passwordHashPort;
    @LocalServerPort
    private int port;

    private final List<Browser> browsers = new ArrayList<>();
    protected Browser junghoon;
    protected String eventPath;
    protected long eventId;
    protected String publicAddress;
    protected long saturday;
    protected long sunday;
    protected long reserved;
    protected long standing;
    protected List<Long> seats;

    @BeforeEach
    protected void createPlay() throws Exception {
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
    protected void closeBrowsers() {
        browsers.forEach(browser -> browser.client.close());
    }

    /** 30% 할인, 한 장. */
    protected void addEarlyBirdOfOne() throws Exception {
        junghoon.send("POST", eventPath + "/early-birds", Map.of("discount", Map.of("method", "RATE", "value", 30),
                "period", Map.of("startsAt", "2026-01-01T00:00:00+09:00", "endsAt", "2027-05-01T00:00:00+09:00"), "quantity", 1,
                "singleSessionExcluded", false, "excludedZoneIds", List.of(), "excludedBundleProductIds", List.of()), 201);
    }

    protected void openSales() throws Exception {
        assertThat(junghoon.send("POST", eventPath + "/sales-start", null, 200).get("status").asString()).isEqualTo("ON_SALE");
    }

    protected JsonNode start(Browser audience, long sessionId) throws Exception {
        return audience.send("POST", holdsPath(), Map.of("sessionIds", List.of(sessionId)), 200);
    }

    protected JsonNode chooseStanding(Browser audience, long holdId, int count, int expectedStatus) throws Exception {
        return audience.send("PUT", "/api/audience/seat-holds/" + holdId + "/quantity", Map.of("zoneId", standing, "count", count), expectedStatus);
    }

    /** 취소 규정만 확인하고 결제를 요청한다. */
    protected JsonNode requestPayment(Browser audience, long holdId, String couponCode, int expectedStatus) throws Exception {
        return audience.send("POST", bookingsPath(holdId), paymentRequest(couponCode, "CANCELLATION_POLICY"), expectedStatus);
    }

    /** 승인을 요청했는데 답을 못 받은 채로 둔다. */
    protected void leaveUnconfirmed(long holdId) {
        jdbcTemplate.update("UPDATE booking SET status = 'NEEDS_CONFIRMATION', payment_key = booking_number, approval_requested_at = now() "
                + "WHERE seat_hold_id = ?", holdId);
    }

    /** 앞에서부터 좌석을 그만큼 고른 토요일 선점. */
    protected long holdSeats(Browser audience, int count) throws Exception {
        long hold = start(audience, saturday).get("holdId").asLong();
        for (long seat : seats.subList(0, count)) {
            audience.send("PUT", seatPath(hold, seat), null, 200);
        }
        return hold;
    }

    protected void issueCoupon(String code, int percent, int usageLimit) throws Exception {
        junghoon.send("POST", eventPath + "/coupons", Map.of("code", code, "discount", Map.of("method", "RATE", "value", percent), "usageLimit",
                usageLimit, "onePerPerson", true, "validity", Map.of("startsAt", "2026-01-01T00:00:00+09:00", "endsAt",
                        "2027-05-01T00:00:00+09:00")), 201);
    }

    protected static Map<String, Object> paymentRequest(String couponCode, String... agreedConsents) {
        Map<String, Object> request = new HashMap<>(Map.of("agreedConsents", List.of(agreedConsents)));
        request.put("couponCode", couponCode);
        return request;
    }

    protected static String bookingsPath(long holdId) {
        return "/api/audience/seat-holds/" + holdId + "/bookings";
    }

    protected String stateOf(Browser audience, long holdId, long seatId) throws Exception {
        for (JsonNode seat : audience.send("GET", selectionPath(holdId), null, 200).get("blocks").get(0).get("seats")) {
            if (seat.get("seatId").asLong() == seatId) {
                return seat.get("state").asString();
            }
        }
        throw new AssertionError("선택 화면에 없는 좌석: " + seatId);
    }

    protected String holdsPath() {
        return "/api/audience/events/" + publicAddress + "/seat-holds";
    }

    protected static String seatPath(long holdId, long seatId) {
        return "/api/audience/seat-holds/" + holdId + "/seats/" + seatId;
    }

    protected static String selectionPath(long holdId) {
        return "/api/audience/seat-holds/" + holdId + "/seat-selection";
    }

    protected long heldSeats() {
        return count("SELECT count(*) FROM seat_stock WHERE event_id = ? AND status = 'HELD'");
    }

    protected int heldCount(long sessionId) {
        Integer held = jdbcTemplate.queryForObject("SELECT held_count FROM quantity_zone_stock WHERE session_id = ? AND zone_id = ?", Integer.class,
                sessionId, standing);
        assertThat(held).isNotNull();
        return held;
    }

    protected long count(String sql) {
        Long count = jdbcTemplate.queryForObject(sql, Long.class, eventId);
        assertThat(count).isNotNull();
        return count;
    }

    protected String passwordHash() {
        return passwordHashPort.hash(new NewPassword(PASSWORD)).value();
    }

    /** 가입하고 로그인한 관객 한 명. */
    protected Browser audience() throws Exception {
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
    protected static List<HttpResponse<String>> atOnce(Callable<HttpResponse<String>> one, Callable<HttpResponse<String>> other) throws Exception {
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
    public final class Browser {

        private final HttpClient client = HttpClient.newBuilder().cookieHandler(new CookieManager()).build();

        public Browser() {
            browsers.add(this);
        }

        public JsonNode send(String method, String path, Object body, int expectedStatus) throws Exception {
            HttpResponse<String> response = exchange(method, path, body);
            assertThat(response.statusCode()).as(method + " " + path + " " + response.body()).isEqualTo(expectedStatus);
            return response.body().isEmpty() ? null : jsonMapper.readTree(response.body());
        }

        public HttpResponse<String> exchange(String method, String path, Object body) throws Exception {
            HttpRequest.Builder request = HttpRequest.newBuilder(uri(path)).header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                    .method(method, body == null ? HttpRequest.BodyPublishers.noBody()
                            : HttpRequest.BodyPublishers.ofString(jsonMapper.writeValueAsString(body), StandardCharsets.UTF_8));
            if (!method.equals("GET")) {
                request.header("X-CSRF-TOKEN", csrfToken(path));
            }
            return client.send(request.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        }

        public String csrfToken(String path) throws Exception {
            HttpResponse<String> response = client.send(HttpRequest.newBuilder(uri(LoginArea.csrfTokenPathOf(path))).build(),
                    HttpResponse.BodyHandlers.ofString());
            return jsonMapper.readValue(response.body(), CsrfTokenResponse.class).token();
        }
    }

    protected URI uri(String path) {
        return URI.create("http://localhost:" + port + path);
    }
}
