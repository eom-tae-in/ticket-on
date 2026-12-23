package com.ticketon.api.event;

import static org.assertj.core.api.Assertions.assertThat;

import com.ticketon.api.security.CsrfTokenResponse;
import com.ticketon.api.security.LoginArea;
import com.ticketon.application.account.port.out.PasswordHashPort;
import com.ticketon.common.KoreanTime;
import com.ticketon.domain.account.NewPassword;
import java.net.CookieManager;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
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
 * 공개 화면의 통합 테스트가 함께 쓰는 준비 — 진짜 PostgreSQL 위의 서버에 실제 API로 행사를 만들고 판매를 시작한다. 테스트마다 다른 말({@link #suffix})을
 * 제목과 주최자명에 넣어 같은 DB를 쓰는 다른 테스트의 행사와 가른다. 날짜는 오늘(한국 날짜)에서 센다.
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@Testcontainers(disabledWithoutDocker = true)
abstract class PublicEventTestSupport {

    private static final String PASSWORD = "junghoon1234";

    @Autowired
    protected JsonMapper jsonMapper;

    @Autowired
    protected JdbcTemplate jdbcTemplate;

    @Autowired
    private PasswordHashPort passwordHashPort;

    @LocalServerPort
    private int port;

    private final List<Browser> browsers = new ArrayList<>();

    protected String suffix;
    protected LocalDate today;
    protected Browser junghoon;
    protected long organizerId;
    protected String organizerName;

    @BeforeEach
    void storeOrganizer() throws Exception {
        suffix = UUID.randomUUID().toString().substring(0, 8);
        today = LocalDate.now(KoreanTime.ZONE);
        organizerName = "극단 새벽 " + suffix;
        String email = "junghoon-" + suffix + "@example.com";
        Long staff = jdbcTemplate.queryForObject("""
                INSERT INTO staff_account (status, name, nickname, email, email_lowercase, password_hash, signed_up_at, email_verified_at)
                VALUES ('ACTIVE', '박정훈', ?, ?, ?, ?, now() - interval '30 days', now() - interval '30 days')
                RETURNING id""", Long.class, "정훈" + suffix, email, email, passwordHash());
        organizerId = queryLong("INSERT INTO organizer (name, status) VALUES (?, 'ACTIVE') RETURNING id", organizerName);
        jdbcTemplate.update("""
                INSERT INTO staff_membership (organizer_id, staff_account_id, role, started_at)
                VALUES (?, ?, 'OWNER', now() - interval '30 days')""", organizerId, staff);
        junghoon = new Browser();
        junghoon.send("POST", "/api/auth/staff/login", Map.of("email", email, "password", PASSWORD), 200);
    }

    @AfterEach
    void closeBrowsers() {
        browsers.forEach(browser -> browser.client.close());
    }

    /** 회차형 행사 하나 — 날짜마다 19:00~21:00, R석(지정형 2×4, 5만 원)과 스탠딩(수량형, 3만 원). 아직 작성 중이다. */
    protected TestEvent createPlay(String title, int standingCapacity, LocalDate... dates) throws Exception {
        TestEvent event = createEvent(title, "PERFORMANCE", "연극");
        junghoon.send("PUT", event.path() + "/schedule/session-mode", Map.of("sessionMode", "TIMED"), 200);
        for (LocalDate date : dates) {
            junghoon.send("POST", event.path() + "/schedule/sessions", Map.of("date", date.toString(), "startTime", "19:00", "endTime", "21:00"), 201);
        }
        long reserved = junghoon.send("POST", event.path() + "/zones", Map.of("kind", "DESIGNATED", "name", "R석", "color", "#FFAA00",
                "basePrice", 50_000), 201).get("zoneId").asLong();
        addStanding(event, standingCapacity);
        junghoon.send("POST", event.path() + "/blocks", Map.of("name", "1층", "rows", 2, "columns", 4), 201);
        List<Long> seats = jdbcTemplate.queryForList("SELECT id FROM event_seat WHERE event_id = ? ORDER BY id", Long.class, event.id());
        junghoon.send("PUT", event.path() + "/seats/zone", Map.of("seatIds", seats, "zoneId", reserved), 200);
        return event;
    }

    protected TestEvent createEvent(String title, String type, String categoryName) throws Exception {
        String events = "/api/organizer/organizers/" + organizerId + "/events";
        long id = junghoon.send("POST", events, Map.of("title", title, "type", type, "categoryName", categoryName, "introduction",
                "극단 새벽의 신작입니다.", "venueName", "새벽 소극장", "venueAddress", "서울특별시 종로구 대학로 1"), 201).get("eventId").asLong();
        jdbcTemplate.update("UPDATE event SET poster_file_key = ? WHERE id = ?", UUID.randomUUID().toString().replace("-", "") + ".jpg", id);
        return new TestEvent(id, events + "/" + id, jdbcTemplate.queryForObject("SELECT public_address FROM event WHERE id = ?", String.class, id));
    }

    protected long addStanding(TestEvent event, int capacity) throws Exception {
        return junghoon.send("POST", event.path() + "/zones", Map.of("kind", "QUANTITY", "name", "스탠딩", "color", "#30A46C", "basePrice", 30_000,
                "capacity", capacity), 201).get("zoneId").asLong();
    }

    protected void startSales(TestEvent event) throws Exception {
        junghoon.send("POST", event.path() + "/sales-start", null, 200);
    }

    protected void changeVisibility(TestEvent event, String visibility) {
        jdbcTemplate.update("UPDATE event SET visibility = ? WHERE id = ?", visibility, event.id());
    }

    /** 그 날짜 회차의 스탠딩을 이만큼만 남긴다. 좌석은 모두 판매 제외한다. */
    protected void leaveOnly(TestEvent event, LocalDate date, int remaining) {
        long sessionId = sessionOn(event, date);
        jdbcTemplate.update("UPDATE quantity_zone_stock SET sold_count = capacity - ? WHERE session_id = ?", remaining, sessionId);
        jdbcTemplate.update("UPDATE seat_stock SET status = 'EXCLUDED' WHERE session_id = ?", sessionId);
    }

    protected long sessionOn(TestEvent event, LocalDate date) {
        return queryLong("""
                SELECT s.id FROM event_session s JOIN event_date d ON d.id = s.date_id
                WHERE s.event_id = ? AND d.calendar_date = ? ORDER BY s.id LIMIT 1""", event.id(), date);
    }

    protected long queryLong(String sql, Object... arguments) {
        Long value = jdbcTemplate.queryForObject(sql, Long.class, arguments);
        assertThat(value).isNotNull();
        return value;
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
        browser.logInAudience(email);
        return browser;
    }

    private String passwordHash() {
        return passwordHashPort.hash(new NewPassword(PASSWORD)).value();
    }

    /**
     * @param path 주최 관리의 행사 주소
     */
    protected record TestEvent(long id, String path, String publicAddress) {
    }

    /** 브라우저 하나 — 쿠키를 기억하고 바꾸는 요청에는 CSRF 토큰을 싣는다. */
    protected final class Browser {

        private final HttpClient client = HttpClient.newBuilder().cookieHandler(new CookieManager()).build();

        protected Browser() {
            browsers.add(this);
        }

        private void logInAudience(String email) throws Exception {
            send("POST", "/api/auth/audience/login", new HashMap<>(Map.of("email", email, "password", PASSWORD)), 200);
        }

        protected JsonNode get(String path) throws Exception {
            return send("GET", path, null, 200);
        }

        protected JsonNode send(String method, String path, Object body, int expectedStatus) throws Exception {
            HttpRequest.Builder request = HttpRequest.newBuilder(uri(path)).header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                    .method(method, body == null ? HttpRequest.BodyPublishers.noBody()
                            : HttpRequest.BodyPublishers.ofString(jsonMapper.writeValueAsString(body), StandardCharsets.UTF_8));
            if (!method.equals("GET")) {
                request.header("X-CSRF-TOKEN", csrfToken(path));
            }
            HttpResponse<String> response = client.send(request.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            assertThat(response.statusCode()).as(method + " " + path + " " + response.body()).isEqualTo(expectedStatus);
            return response.body().isEmpty() ? null : jsonMapper.readTree(response.body());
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
