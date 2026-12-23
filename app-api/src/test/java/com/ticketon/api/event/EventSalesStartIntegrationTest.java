package com.ticketon.api.event;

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
import java.util.List;
import java.util.Map;
import java.util.UUID;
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
 * 서버 전체를 진짜 PostgreSQL로 띄우고 실제 HTTP 요청으로 위저드 7단계의 검토 · 미리보기 링크 · 판매 시작과 행사 운영의 판매 중단 · 재개를 돌린다(#58 · #59 완료 조건). 늦여름(docs/15
 * 이도현)의 3일 페스티벌이다. 포스터는 파일을 올리지 않고 표에 열쇠만 넣는다. Docker가 없는 환경에서는 건너뛴다.
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@Testcontainers(disabledWithoutDocker = true)
@DisplayName("위저드 7단계 — 검토 · 미리보기 링크 · 판매 시작 (진짜 PostgreSQL · 실제 서버)")
class EventSalesStartIntegrationTest {

    private static final String PASSWORD = "dohyun1234!";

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

    private HttpClient browser;
    private String eventPath;
    private long eventId;

    @BeforeEach
    void createEvent() throws Exception {
        browser = HttpClient.newBuilder().cookieHandler(new CookieManager()).build();
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String email = "dohyun-" + suffix + "@example.com";
        Long dohyun = jdbcTemplate.queryForObject("""
                INSERT INTO staff_account (status, name, nickname, email, email_lowercase, password_hash, signed_up_at, email_verified_at)
                VALUES ('ACTIVE', '이도현', ?, ?, ?, ?, now() - interval '30 days', now() - interval '30 days')
                RETURNING id""", Long.class, "도현" + suffix, email, email, passwordHashPort.hash(new NewPassword(PASSWORD)).value());
        Long lateSummer = jdbcTemplate.queryForObject("INSERT INTO organizer (name, status) VALUES (?, 'ACTIVE') RETURNING id", Long.class,
                "늦여름 " + suffix);
        jdbcTemplate.update("""
                INSERT INTO staff_membership (organizer_id, staff_account_id, role, started_at)
                VALUES (?, ?, 'OWNER', now() - interval '30 days')""", lateSummer, dohyun);
        send("POST", "/api/auth/staff/login", Map.of("email", email, "password", PASSWORD), 200);
        String events = "/api/organizer/organizers/" + lateSummer + "/events";
        eventId = send("POST", events, Map.of("title", "2027 늦여름 페스티벌", "type", "FESTIVAL", "categoryName", "음악",
                "introduction", "3일간의 야외 인디 음악 페스티벌입니다.", "venueName", "한강 난지공원", "venueAddress", "서울특별시 마포구 하늘공원로 108"), 201)
                .get("eventId").asLong();
        eventPath = events + "/" + eventId;
    }

    @AfterEach
    void closeBrowser() {
        browser.close();
    }

    @Test
    @DisplayName("1단계만 저장한 행사는 포스터 · 회차 · 구역이 빠졌다고 단계와 함께 알려 주고 작성 중 그대로다")
    void missingEverything() throws Exception {
        JsonNode review = send("GET", eventPath + "/sales-start", null, 200);
        assertThat(review.get("gaps")).extracting(gap -> gap.get("stepNumber").asInt() + " " + gap.get("requirement").asString())
                .containsExactly("1 POSTER", "2 SESSION", "3 ZONE");

        JsonNode result = send("POST", eventPath + "/sales-start", null, 200);

        assertThat(result.get("started").asBoolean()).isFalse();
        assertThat(result.get("status").asString()).isEqualTo("DRAFT");
        assertThat(result.get("gaps")).isEqualTo(review.get("gaps"));
        assertThat(savedStatus()).isEqualTo("DRAFT");
        assertThat(count("SELECT count(*) FROM event_change_history WHERE event_id = ?")).isZero();
        assertThat(salesStartRecords()).isZero();
    }

    @Test
    @DisplayName("좌석 없는 지정형 구역은 3단계, 묶은 날짜가 지워진 묶음권은 4단계로 이름과 함께 보낸다")
    void namesWhatIsWrong() throws Exception {
        complete();
        send("POST", eventPath + "/zones", Map.of("kind", "DESIGNATED", "name", "테이블석", "color", "#FFAA00", "basePrice", 60_000), 201);
        JsonNode sessions = send("GET", eventPath + "/pricing", null, 200).get("sessions");
        long standing = send("GET", eventPath + "/pricing", null, 200).get("zones").get(0).get("zoneId").asLong();
        send("POST", eventPath + "/bundle-products", Map.of("name", "2일권", "dateIds",
                List.of(sessions.get(0).get("dateId").asLong(), sessions.get(1).get("dateId").asLong()), "zoneIds", List.of(standing),
                "discountRate", 3), 201);
        send("DELETE", eventPath + "/schedule/dates/2027-05-04", null, 204);

        assertThat(send("POST", eventPath + "/sales-start", null, 200).get("gaps"))
                .extracting(gap -> gap.get("stepNumber").asInt() + " " + gap.get("requirement").asString() + " "
                        + gap.get("names").get(0).asString())
                .containsExactly("3 SEAT_IN_ZONE 테이블석", "4 SELLABLE_BUNDLE_PRODUCT 2일권");
    }

    @Test
    @DisplayName("모두 갖추고 오픈 시각이 앞날이면 판매 대기가 되고 변경 이력 첫 버전과 조작 기록이 남으며, 다시 누르면 막힌다")
    void startsSales() throws Exception {
        complete();
        jdbcTemplate.update("UPDATE event SET booking_opens_at = '2027-04-01T11:00:00Z' WHERE id = ?", eventId);

        JsonNode result = send("POST", eventPath + "/sales-start", null, 200);

        assertThat(result.get("started").asBoolean()).isTrue();
        assertThat(result.get("status").asString()).isEqualTo("AWAITING_OPEN");
        assertThat(savedStatus()).isEqualTo("AWAITING_OPEN");
        assertThat(count("SELECT count(*) FROM event_change_history WHERE event_id = ?")).isGreaterThanOrEqualTo(3);
        assertThat(salesStartRecords()).isEqualTo(1);
        assertThat(send("POST", eventPath + "/sales-start", null, 409).get("code").asString()).isEqualTo("SALES_ALREADY_STARTED");
        assertThat(salesStartRecords()).isEqualTo(1);
    }

    @Test
    @DisplayName("오픈 시각을 비워 두면 누르는 순간 판매 중이 된다")
    void opensAtOnce() throws Exception {
        complete();

        assertThat(send("POST", eventPath + "/sales-start", null, 200).get("status").asString()).isEqualTo("ON_SALE");
        assertThat(savedStatus()).isEqualTo("ON_SALE");
    }

    @Test
    @DisplayName("미리보기 열쇠는 공개 주소와 다른 추측할 수 없는 값이고, 다시 불러도 같다")
    void previewLink() throws Exception {
        JsonNode first = send("POST", eventPath + "/preview-link", null, 200);

        assertThat(first.get("previewToken").asString()).matches("[A-Za-z0-9_-]{32}")
                .isNotEqualTo(first.get("publicAddress").asString());
        assertThat(send("POST", eventPath + "/preview-link", null, 200)).isEqualTo(first);
    }

    @Test
    @DisplayName("다른 주최자의 운영진은 검토도 판매 시작도 미리보기도 할 수 없다")
    void otherOrganizer() throws Exception {
        String path = "/api/organizer/organizers/999999/events/" + eventId;

        assertThat(send("GET", path + "/sales-start", null, 403).get("code").asString()).isEqualTo("NOT_ORGANIZER_STAFF");
        send("POST", path + "/sales-start", null, 403);
        send("POST", path + "/preview-link", null, 403);
    }

    @Test
    @DisplayName("판매를 멈추면 사유와 함께 멈춘 상태가 되고 재개하면 다시 판매 중이며, 중단 이력과 조작 기록이 남는다")
    void pausesAndResumes() throws Exception {
        complete();
        assertThat(send("GET", eventPath + "/sales", null, 200).get("pausable").asBoolean()).isFalse();
        assertThat(send("POST", eventPath + "/sales/pause", Map.of(), 409).get("code").asString()).isEqualTo("SALES_NOT_PAUSABLE");
        send("POST", eventPath + "/sales-start", null, 200);
        assertThat(send("POST", eventPath + "/sales/resume", null, 409).get("code").asString()).isEqualTo("SALES_NOT_PAUSED");
        send("POST", eventPath + "/sales/pause", Map.of("reason", "가".repeat(51)), 400);

        JsonNode paused = send("POST", eventPath + "/sales/pause", Map.of("reason", " 좌석 배치를 다시 확인하고 있습니다 "), 200);

        assertThat(paused.get("status").asString()).isEqualTo("SALES_PAUSED");
        assertThat(paused.get("resumeOption").asString()).isEqualTo("AVAILABLE");
        assertThat(paused.get("pauseReason").asString()).isEqualTo("좌석 배치를 다시 확인하고 있습니다");
        assertThat(send("GET", eventPath + "/sales", null, 200)).isEqualTo(paused);
        assertThat(send("POST", eventPath + "/sales/pause", Map.of(), 409).get("code").asString()).isEqualTo("SALES_ALREADY_PAUSED");

        JsonNode resumed = send("POST", eventPath + "/sales/resume", null, 200);

        assertThat(resumed.get("status").asString()).isEqualTo("ON_SALE");
        assertThat(resumed.get("pausable").asBoolean()).isTrue();
        assertThat(count("SELECT count(*) FROM event_sales_pause WHERE event_id = ? AND ended_at IS NOT NULL")).isEqualTo(1);
        assertThat(count("SELECT count(*) FROM staff_operation_record WHERE target_id = ? AND summary IN ('판매 중단', '판매 재개')")).isEqualTo(2);
    }

    @Test
    @DisplayName("관리자 조치로 멈춘 판매는 재개 버튼에 표시되고 주최자가 풀 수 없다")
    void heldByAdmin() throws Exception {
        complete();
        send("POST", eventPath + "/sales-start", null, 200);
        Long admin = jdbcTemplate.queryForObject("SELECT min(id) FROM admin_account", Long.class);
        if (admin == null) {
            admin = jdbcTemplate.queryForObject("""
                    INSERT INTO admin_account (grade, email, email_lowercase, password_hash, issued_at)
                    VALUES ('ADMIN', 'admin@example.com', 'admin@example.com', '{test}hashed', now()) RETURNING id""", Long.class);
        }
        jdbcTemplate.update("INSERT INTO event_sales_pause (event_id, sequence_number, cause, paused_by_admin_account_id, paused_at) "
                + "VALUES (?, 0, 'ADMIN_PAGE_TAKEDOWN', ?, now())", eventId, admin);
        jdbcTemplate.update("UPDATE event SET status = 'SALES_PAUSED' WHERE id = ?", eventId);

        assertThat(send("GET", eventPath + "/sales", null, 200).get("resumeOption").asString()).isEqualTo("HELD_BY_ADMIN");
        assertThat(send("POST", eventPath + "/sales/resume", null, 409).get("code").asString()).isEqualTo("SALES_HELD_BY_ADMIN");
        assertThat(savedStatus()).isEqualTo("SALES_PAUSED");
    }

    /** 포스터, 종일형 5/3 · 5/4 · 5/5, 스탠딩A 800명 35,000원. */
    private void complete() throws Exception {
        jdbcTemplate.update("UPDATE event SET poster_file_key = ? WHERE id = ?",
                (UUID.randomUUID().toString().replace("-", "")) + ".jpg", eventId);
        send("PUT", eventPath + "/schedule/session-mode", Map.of("sessionMode", "ALL_DAY", "defaultOperatingHours",
                Map.of("openTime", "12:00", "closeTime", "22:00")), 200);
        for (String date : List.of("2027-05-03", "2027-05-04", "2027-05-05")) {
            send("POST", eventPath + "/schedule/dates", Map.of("date", date), 201);
        }
        send("POST", eventPath + "/zones", Map.of("kind", "QUANTITY", "name", "스탠딩A", "color", "#30A46C", "basePrice", 35_000,
                "capacity", 800), 201);
    }

    private String savedStatus() {
        return jdbcTemplate.queryForObject("SELECT status FROM event WHERE id = ?", String.class, eventId);
    }

    private long salesStartRecords() {
        return count("SELECT count(*) FROM staff_operation_record WHERE target_kind = 'EVENT' AND target_id = ? AND summary = '판매 시작'");
    }

    private long count(String sql) {
        Long count = jdbcTemplate.queryForObject(sql, Long.class, eventId);
        assertThat(count).isNotNull();
        return count;
    }

    private JsonNode send(String method, String path, Object body, int expectedStatus) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(uri(path)).header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .method(method, body == null ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(jsonMapper.writeValueAsString(body), StandardCharsets.UTF_8));
        if (!method.equals("GET")) {
            request.header("X-CSRF-TOKEN", csrfToken(path));
        }
        HttpResponse<String> response = browser.send(request.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        assertThat(response.statusCode()).as(method + " " + path + " " + response.body()).isEqualTo(expectedStatus);
        return response.body().isEmpty() ? null : jsonMapper.readTree(response.body());
    }

    private String csrfToken(String path) throws Exception {
        HttpResponse<String> response = browser.send(HttpRequest.newBuilder(uri(LoginArea.ofPath(path).csrfTokenPath())).build(),
                HttpResponse.BodyHandlers.ofString());
        return jsonMapper.readValue(response.body(), CsrfTokenResponse.class).token();
    }

    private URI uri(String path) {
        return URI.create("http://localhost:" + port + path);
    }
}
