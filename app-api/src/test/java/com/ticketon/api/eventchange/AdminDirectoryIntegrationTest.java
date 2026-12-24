package com.ticketon.api.eventchange;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.ticketon.application.notification.port.out.EmailSendPort;
import com.ticketon.domain.notification.EmailMessage;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;

/** 주최자 · 운영진 · 행사 찾기와 초기화, 정보 제공, 카테고리 승격(#129~#132). Docker가 없는 환경에서는 건너뛴다. */
@DisplayName("관리자 목록과 초기화 (진짜 PostgreSQL · 실제 서버)")
class AdminDirectoryIntegrationTest extends EventChangeTestSupport {

    @Container
    @ServiceConnection
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    @MockitoSpyBean
    private EmailSendPort emailSendPort;

    private long organizerId;
    private String organizerName;
    private long ownerId;
    private String ownerEmail;

    @BeforeEach
    void findOrganizer() {
        organizerId = count("SELECT organizer_id FROM event WHERE id = ?");
        organizerName = jdbcTemplate.queryForObject("SELECT name FROM organizer WHERE id = ?", String.class, organizerId);
        ownerId = count("SELECT staff_account_id FROM staff_membership JOIN event USING (organizer_id) WHERE event.id = ?");
        ownerEmail = jdbcTemplate.queryForObject("SELECT email FROM staff_account WHERE id = ?", String.class, ownerId);
    }

    @Test
    @DisplayName("주최자는 이름 일부나 소유자 이메일로 찾고, 닫힌 주최자도 보인다")
    void organizers() throws Exception {
        Browser admin = admin();
        for (String keyword : List.of(organizerName.substring(3), ownerEmail.toUpperCase())) {
            JsonNode found = organizers(admin, "ACTIVE", keyword);
            assertThat(found.get("total").asInt()).as(keyword).isEqualTo(1);
            assertThat(found.get("organizers").get(0).get("ownerEmail").asString()).isEqualTo(ownerEmail);
        }
        assertThat(organizers(admin, "ALL", ownerEmail.substring(2)).get("total").asInt()).as("이메일은 전체가 같아야 한다").isZero();

        jdbcTemplate.update("UPDATE staff_membership SET ended_at = now() WHERE organizer_id = ?", organizerId);
        jdbcTemplate.update("UPDATE organizer SET status = 'CLOSED', closed_at = now() WHERE id = ?", organizerId);

        assertThat(organizers(admin, "ACTIVE", organizerName).get("total").asInt()).isZero();
        JsonNode closed = organizers(admin, "CLOSED", organizerName);
        assertThat(closed.get("organizers").get(0).get("ownerEmail").isNull()).isTrue();
        assertThat(closed.get("counts").get("closed").asInt()).isPositive();
        junghoon.send("GET", "/api/admin/organizers", null, 401);
    }

    @Test
    @DisplayName("주최자 상세에 취소 · 소유자 변경 · 운영진 조작이 남는다")
    void dossier() throws Exception {
        openSales();
        buySeats(audience(), 1);
        gatewayRefunds();
        junghoon.send("POST", sessionPath(saturday, "cancellation"), organizerCause(), 200);
        handOverOwnership();

        JsonNode dossier = admin().send("GET", "/api/admin/organizers/" + organizerId, null, 200);

        assertThat(dossier.get("summary").get("cancelledSessions").asInt()).isEqualTo(1);
        assertThat(dossier.get("cancellations").get(0).get("sessions").asInt()).isEqualTo(1);
        assertThat(dossier.get("cancellations").get(0).get("byAdmin").asBoolean()).isFalse();
        assertThat(dossier.get("staff")).hasSize(2);
        assertThat(dossier.get("events").get(0).get("title").asString()).isEqualTo(TITLE);
        assertThat(dossier.get("operations")).isNotEmpty();
        assertThat(codeOf(admin().send("GET", "/api/admin/organizers/999999999", null, 404))).isEqualTo("ORGANIZER_NOT_FOUND");
    }

    @Test
    @DisplayName("로고를 초기화하면 지워지고 운영진에게 메일이 간다")
    void resetLogo() throws Exception {
        Browser admin = admin();
        String path = "/api/admin/organizers/" + organizerId + "/logo-reset";
        assertThat(codeOf(admin.send("POST", path, null, 404))).isEqualTo("ORGANIZER_LOGO_NOT_FOUND");
        jdbcTemplate.update("UPDATE organizer SET logo_file_key = ? WHERE id = ?", "0123456789abcdef0123456789abcdef.png", organizerId);

        admin.send("POST", path, null, 204);

        assertThat(admin.send("GET", "/api/admin/organizers/" + organizerId, null, 200).get("logoUrl").isNull()).isTrue();
        awaitMail("'" + organizerName + "'의 로고가 운영 정책에 맞지 않아");
        assertThat(operations("ORGANIZER", organizerId)).hasSize(1);
    }

    @Test
    @DisplayName("운영진을 이메일로 찾아 닉네임과 소개를 초기화한다")
    void resetStaffProfile() throws Exception {
        jdbcTemplate.update("UPDATE staff_account SET introduction = '좋은 공연을 만듭니다' WHERE id = ?", ownerId);
        Browser admin = admin();
        JsonNode before = admin.send("POST", "/api/admin/staff/search", Map.of("keyword", ownerEmail.toUpperCase()), 200);
        assertThat(before.get("introduction").asString()).isEqualTo("좋은 공연을 만듭니다");
        assertThat(before.get("affiliations").get(0).get("organizerName").asString()).isEqualTo(organizerName);
        String staff = "/api/admin/staff/" + before.get("staffAccountId").asLong();

        admin.send("POST", staff + "/introduction-reset", null, 204);
        admin.send("POST", staff + "/nickname-reset", null, 204);

        JsonNode after = admin.send("POST", "/api/admin/staff/search", Map.of("keyword", ownerEmail), 200);
        assertThat(after.get("introduction").isNull()).isTrue();
        assertThat(after.get("nickname").asString()).isNotEqualTo(before.get("nickname").asString());
        assertThat(codeOf(admin.send("POST", staff + "/introduction-reset", null, 404))).isEqualTo("STAFF_INTRODUCTION_NOT_FOUND");
        assertThat(codeOf(admin.send("POST", "/api/admin/staff/search", Map.of("keyword", before.get("nickname").asString()), 404)))
                .isEqualTo("STAFF_NOT_FOUND");
        assertThat(operations("STAFF_ACCOUNT", ownerId)).hasSize(2);
        awaitMail("닉네임");
    }

    @Test
    @DisplayName("작성 중인 행사도 목록에 보이고, 암호가 걸린 행사를 관리자는 암호 없이 연다")
    void events() throws Exception {
        Browser admin = admin();
        String keyword = "?keyword=" + URLEncoder.encode(organizerName, StandardCharsets.UTF_8);
        assertThat(admin.send("GET", "/api/admin/events" + keyword, null, 200).get("events").get(0).get("eventId").asLong()).isEqualTo(eventId);
        assertThat(admin.send("GET", "/api/admin/events" + keyword + "&filter=ON_SALE", null, 200).get("total").asInt()).isZero();
        admin.send("GET", "/api/admin/event-pages/" + publicAddress, null, 200);
        audience().send("GET", "/api/public/events/" + publicAddress, null, 404);

        openSales();
        jdbcTemplate.update("UPDATE event SET visibility = 'PASSWORD_PROTECTED', password_hash = ? WHERE id = ?", passwordHash(), eventId);

        audience().send("GET", "/api/public/events/" + publicAddress, null, 403);
        assertThat(admin.send("GET", "/api/admin/event-pages/" + publicAddress, null, 200).toString()).contains("극단 새벽의 신작입니다.");
        assertThat(admin.send("GET", "/api/admin/events" + keyword + "&filter=ON_SALE", null, 200).get("events").get(0).get("visibility")
                .asString()).isEqualTo("PASSWORD_PROTECTED");
    }

    @Test
    @DisplayName("기타에 적은 장르를 세고, 승격하면 집계에서 빠지고 정식 카테고리로 고를 수 있다")
    void promoteCategory() throws Exception {
        Browser admin = admin();
        for (int each = 0; each < 3; each++) {
            junghoon.send("POST", "/api/organizer/organizers/" + organizerId + "/events", Map.of("title", "낭독의 밤 " + each, "type", "PERFORMANCE",
                    "categoryName", "기타", "genreName", "낭독극", "introduction", "희곡을 소리 내어 읽습니다.", "venueName", "새벽 소극장", "venueAddress", "서울특별시 종로구 대학로 1"), 201);
        }
        assertThat(genres(admin)).contains("낭독극 3");

        admin.send("POST", "/api/admin/categories", Map.of("type", "PERFORMANCE", "name", " 낭독극 "), 204);

        assertThat(genres(admin)).doesNotContain("낭독극 3");
        assertThat(junghoon.send("GET", "/api/organizer/event-categories", null, 200).toString()).contains("낭독극");
        assertThat(codeOf(admin.send("POST", "/api/admin/categories", Map.of("type", "PERFORMANCE", "name", "낭독극"), 409)))
                .isEqualTo("EVENT_CATEGORY_ALREADY_EXISTS");
        admin.send("POST", "/api/admin/categories", Map.of("type", "PERFORMANCE", "name", "기타"), 400);
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM event WHERE genre_name = '낭독극' AND organizer_id = ?", Long.class,
                organizerId)).as("이미 만든 행사는 그대로").isEqualTo(3);
    }

    @Test
    @DisplayName("비사업자의 연락처는 요청을 등록해야 보이고, 제공하면 관객에게 메일로 가고 근거가 남는다")
    void provideInformation() throws Exception {
        approvedApplication();
        openSales();
        long booking = buySeats(audience(), 1);
        Browser admin = admin();
        assertThat(admin.send("GET", "/api/admin/organizers/" + organizerId, null, 200).toString()).doesNotContain("010-2345-6789");

        long request = register(admin, booking, 201).get("requestId").asLong();

        assertThat(waiting(admin)).contains(request);
        String path = "/api/admin/organizer-information-requests/" + request;
        assertThat(admin.send("GET", path, null, 200).get("contactPhoneNumber").asString()).isEqualTo("010-2345-6789");
        admin.send("POST", path + "/provision", Map.of(), 400);
        admin.send("POST", path + "/provision", Map.of("ground", "OFFICIAL_REQUEST"), 204);

        awaitMail("연락처: 010-2345-6789");
        assertThat(waiting(admin)).doesNotContain(request);
        assertThat(admin.send("GET", path, null, 200).get("ground").asString()).isEqualTo("OFFICIAL_REQUEST");
        assertThat(codeOf(admin.send("POST", path + "/rejection", Map.of("reason", "근거가 없습니다."), 409)))
                .isEqualTo("INFORMATION_REQUEST_ALREADY_CLOSED");
        assertThat(operations("ORGANIZER", organizerId)).hasSize(2);
    }

    @Test
    @DisplayName("사업자 주최자는 신원정보가 이미 공개돼 있어 요청을 받지 않는다")
    void businessIsAlreadyPublic() throws Exception {
        openSales();
        long booking = buySeats(audience(), 1);
        jdbcTemplate.update("""
                UPDATE organizer SET business_status = 'BUSINESS', business_trade_name = '극단 새벽', business_representative_name = '박정훈',
                    business_address = '서울특별시 종로구 대학로 1', business_phone_number = '02-123-4567', business_registration_number = '1234567891',
                    settlement_bank_name = '국민은행', settlement_account_number = '123456-78-901234', settlement_account_holder = '박정훈'
                WHERE id = ?""", organizerId);

        assertThat(codeOf(register(admin(), booking, 409))).isEqualTo("ORGANIZER_INFORMATION_ALREADY_PUBLIC");
    }

    private JsonNode register(Browser admin, long booking, int expectedStatus) throws Exception {
        return admin.send("POST", "/api/admin/bookings/" + booking + "/organizer-information-requests",
                Map.of("requester", "전자거래분쟁조정위원회", "caseNumber", "2027-00000"), expectedStatus);
    }

    private static List<Long> waiting(Browser admin) throws Exception {
        return admin.send("GET", "/api/admin/work-queue", null, 200).get("items").valueStream()
                .filter(item -> item.get("kind").asString().equals("ORGANIZER_INFORMATION_REQUEST")).map(item -> item.get("targetId").asLong()).toList();
    }

    private static JsonNode organizers(Browser admin, String filter, String keyword) throws Exception {
        return admin.send("GET", "/api/admin/organizers?filter=" + filter + "&keyword=" + URLEncoder.encode(keyword, StandardCharsets.UTF_8), null, 200);
    }

    private static List<String> genres(Browser admin) throws Exception {
        return admin.send("GET", "/api/admin/other-genres", null, 200).get("genres").valueStream()
                .map(genre -> genre.get("name").asString() + " " + genre.get("events").asInt()).toList();
    }

    private List<String> operations(String targetKind, long targetId) {
        return jdbcTemplate.queryForList("SELECT summary FROM admin_operation_record WHERE target_kind = ? AND target_id = ?", String.class, targetKind,
                targetId);
    }

    private void approvedApplication() {
        jdbcTemplate.update("""
                INSERT INTO organizer_application (organizer_id, applicant_staff_account_id, kind, status, organizer_type, name, contact_phone_number, email,
                    event_history_or_plan, business_status, settlement_bank_name, settlement_account_number, settlement_account_holder,
                    submitted_at, reviewed_at)
                SELECT organizer_id, staff_account_id, 'NEW', 'APPROVED', 'GROUP', ?, '010-2345-6789', 'saebyeok@example.com', '소극장 정기공연',
                    'NON_BUSINESS', '국민은행', '123456-78-901234', '박정훈', now() - interval '30 days', now() - interval '29 days'
                FROM staff_membership WHERE organizer_id = ? AND role = 'OWNER'""", organizerName, organizerId);
    }

    private void awaitMail(String text) {
        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> assertThat(Mockito.mockingDetails(emailSendPort).getInvocations().stream()
                .map(call -> ((EmailMessage) call.getArgument(0)).body())).anyMatch(body -> body.contains(text)));
    }
}
