package com.ticketon.api.eventchange;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.ticketon.application.notification.port.out.EmailSendPort;
import com.ticketon.domain.notification.EmailMessage;
import java.time.Duration;
import java.time.LocalDate;
import java.util.HashMap;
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

/** 주최자 정지 4단계와 해제, 차단 목록(#122 #123 #124). Docker가 없는 환경에서는 건너뛴다. */
@DisplayName("주최자 정지 (진짜 PostgreSQL · 실제 서버)")
class OrganizerSuspensionIntegrationTest extends EventChangeTestSupport {

    private static final String REASON = "공연이 열리지 않았다는 신고를 확인하고 있습니다.";

    @Container
    @ServiceConnection
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    @MockitoSpyBean
    private EmailSendPort emailSendPort;

    private long organizerId;
    private String organizerName;

    @BeforeEach
    void findOrganizer() {
        organizerId = count("SELECT organizer_id FROM event WHERE id = ?");
        organizerName = jdbcTemplate.queryForObject("SELECT name FROM organizer WHERE id = ?", String.class, organizerId);
    }

    @Test
    @DisplayName("1단계는 새 행사와 판매 시작을 막고, 해제하면 다시 할 수 있다")
    void blockNewEvents() throws Exception {
        Browser admin = admin();
        suspend(admin, "NEW_EVENTS_BLOCKED", Map.of(), 204);

        assertThat(codeOf(createEvent(409))).isEqualTo("ORGANIZER_SUSPENDED");
        assertThat(codeOf(junghoon.send("POST", eventPath + "/sales-start", null, 409))).isNotBlank();
        awaitMail("정지 1단계(신규 개설 차단)");

        admin.send("POST", path("/lift"), null, 204);

        createEvent(201);
        openSales();
        JsonNode screen = admin.send("GET", path(""), null, 200);
        assertThat(screen.get("current").isNull()).isTrue();
        assertThat(screen.get("past").get(0).get("stage").asString()).isEqualTo("NEW_EVENTS_BLOCKED");
        assertThat(codeOf(admin.send("POST", path("/lift"), null, 409))).isEqualTo("ORGANIZER_NOT_SUSPENDED");
    }

    @Test
    @DisplayName("2단계는 고른 행사의 판매만 멈추고 산 표는 그대로 둔다. 해제해도 판매는 주최자가 연다")
    void stopSales() throws Exception {
        openSales();
        Browser seoyeon = audience();
        buySeats(seoyeon, 2);
        Browser admin = admin();
        JsonNode event = admin.send("GET", path(""), null, 200).get("events").get(0);
        assertThat(event.get("bookers").asInt()).isEqualTo(1);
        assertThat(event.get("salesHeld").asBoolean()).isFalse();

        assertThat(codeOf(suspend(admin, "SALES_STOPPED", Map.of(), 409))).isEqualTo("SUSPENSION_EVENT_INVALID");
        assertThat(codeOf(suspend(admin, "SALES_STOPPED", Map.of("eventIds", List.of(eventId, 999_999)), 409)))
                .isEqualTo("SUSPENSION_EVENT_INVALID");
        suspend(admin, "SALES_STOPPED", Map.of("eventIds", List.of(eventId)), 204);

        assertThat(eventStatus()).isEqualTo("SALES_PAUSED");
        assertThat(count("SELECT count(*) FROM ticket WHERE event_id = ? AND cancelled_at IS NULL")).isEqualTo(2);
        assertThat(codeOf(junghoon.send("POST", eventPath + "/sales/resume", null, 409))).isEqualTo("SALES_HELD_BY_ADMIN");
        assertThat(codeOf(suspend(admin, "NEW_EVENTS_BLOCKED", Map.of(), 409))).isEqualTo("SUSPENSION_STAGE_LOWER");

        admin.send("POST", path("/lift"), null, 204);

        assertThat(eventStatus()).isEqualTo("SALES_PAUSED");
        awaitMail("판매를 재개할 수 있습니다: " + TITLE);
        junghoon.send("POST", eventPath + "/sales/resume", null, 200);
        assertThat(eventStatus()).isEqualTo("ON_SALE");
    }

    @Test
    @DisplayName("3단계는 주최자명을 적어야 하고, 남은 회차를 취소해 전원에게 환불과 배상을 한다. 지난 회차는 그대로 둔다")
    void fullRefund() throws Exception {
        openSales();
        Browser seoyeon = audience();
        long booking = buySeats(seoyeon, 2);
        Browser minjae = audience();
        long past = buyStanding(minjae, sunday, 1);
        moveTo(sunday, LocalDate.now().minusDays(3).toString());
        gatewayRefunds();
        Browser admin = admin();
        Map<String, Object> chosen = Map.of("eventIds", List.of(eventId), "organizerName", "다른 이름");
        assertThat(codeOf(suspend(admin, "FULL_REFUND", chosen, 409))).isEqualTo("ORGANIZER_NAME_MISMATCH");

        suspend(admin, "FULL_REFUND", Map.of("eventIds", List.of(eventId), "organizerName", organizerName), 204);

        assertThat(linesOf(history(seoyeon, booking))).contains("PAYMENT 100000", "REFUND 100000");
        assertThat(linesOf(history(minjae, past))).containsExactly("PAYMENT 30000");
        awaitNotices("EVENT_CANCELLED", 1);
        assertThat(jdbcTemplate.queryForList("SELECT initiator FROM organizer_cancellation WHERE event_id = ?", String.class, eventId))
                .containsExactly("ADMIN");
        assertThat(admin.send("GET", path(""), null, 200).get("current").get("stage").asString()).isEqualTo("FULL_REFUND");
    }

    @Test
    @DisplayName("지난 회차도 환불을 고르면 열리지 않은 공연의 표까지 돌려준다")
    void fullRefundIncludingPast() throws Exception {
        openSales();
        Browser seoyeon = audience();
        long booking = buySeats(seoyeon, 1);
        moveTo(saturday, LocalDate.now().minusDays(3).toString());
        moveTo(sunday, LocalDate.now().minusDays(2).toString());
        gatewayRefunds();

        suspend(admin(), "FULL_REFUND", Map.of("eventIds", List.of(eventId), "organizerName", organizerName, "includingPast", true), 204);

        assertThat(linesOf(history(seoyeon, booking))).contains("REFUND 50000");
        assertThat(eventStatus()).isEqualTo("CANCELLED");
    }

    @Test
    @DisplayName("4단계는 최고 관리자만 한다. 모든 행사를 취소하고 주최자를 닫고 소유자를 차단하며, 되돌릴 수 없다")
    void suspendPermanently() throws Exception {
        openSales();
        Browser seoyeon = audience();
        long booking = buySeats(seoyeon, 1);
        gatewayRefunds();
        approvedApplication();
        Map<String, Object> named = Map.of("organizerName", organizerName);
        Browser admin = admin();
        suspend(admin, "PERMANENT", named, 403);
        Browser superAdmin = superAdmin();

        suspend(superAdmin, "PERMANENT", named, 204);

        assertThat(linesOf(history(seoyeon, booking))).contains("REFUND 50000");
        assertThat(jdbcTemplate.queryForObject("SELECT status FROM organizer WHERE id = ?", String.class, organizerId))
                .isEqualTo("PERMANENTLY_SUSPENDED");
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM staff_membership WHERE organizer_id = ? AND ended_at IS NULL", Long.class,
                organizerId)).isZero();
        junghoon.send("GET", eventPath + "/sales", null, 403);
        awaitMail("정지 4단계(영구 정지)");
        assertThat(codeOf(superAdmin.send("POST", path("/lift"), null, 409))).isEqualTo("PERMANENT_SUSPENSION_NOT_LIFTABLE");

        assertThat(codeOf(apply(409))).isEqualTo("STAFF_BLOCKED");
        JsonNode blocks = admin.send("GET", "/api/admin/block-list", null, 200);
        assertThat(blocks.get("organizers").valueStream().map(item -> item.get("name").asString())).contains(organizerName);
        JsonNode owner = blocks.get("staff").valueStream().filter(item -> item.get("organizerName").asString().equals(organizerName)).findFirst()
                .orElseThrow();
        assertThat(owner.get("owner").asBoolean()).isTrue();

        String lift = "/api/admin/block-list/staff/" + owner.get("blockId").asLong() + "/lift";
        admin.send("POST", lift, null, 403);
        superAdmin.send("POST", lift, null, 204);
        superAdmin.send("POST", lift, null, 404);
        apply(201);
    }

    private JsonNode suspend(Browser admin, String stage, Map<String, Object> more, int expectedStatus) throws Exception {
        Map<String, Object> body = new HashMap<>(more);
        body.put("stage", stage);
        body.put("reason", REASON);
        return admin.send("POST", path(""), body, expectedStatus);
    }

    private JsonNode createEvent(int expectedStatus) throws Exception {
        return junghoon.send("POST", "/api/organizer/organizers/" + organizerId + "/events", Map.of("title", "다음 공연", "type", "PERFORMANCE",
                "categoryName", "연극", "introduction", "새 작품입니다.", "venueName", "새벽 소극장", "venueAddress", "서울특별시 종로구 대학로 1"),
                expectedStatus);
    }

    private JsonNode apply(int expectedStatus) throws Exception {
        return junghoon.send("POST", "/api/organizer/applications", Map.of("organizerType", "GROUP", "name", "극단 다시",
                "contactPhoneNumber", "010-2345-6789", "email", "again@example.com", "websiteAndSnsLinks", List.of(),
                "eventHistoryOrPlan", "가을 정기공연을 올립니다.", "businessStatus", "NON_BUSINESS",
                "settlementAccount", Map.of("bankName", "국민은행", "accountNumber", "123456-78-901234", "accountHolder", "박정훈")), expectedStatus);
    }

    /** 승인된 신청서 — 차단 목록에 연락처를 보인다. */
    private void approvedApplication() {
        jdbcTemplate.update("""
                INSERT INTO organizer_application (organizer_id, applicant_staff_account_id, kind, status, organizer_type, name, contact_phone_number, email,
                    event_history_or_plan, business_status, settlement_bank_name, settlement_account_number, settlement_account_holder,
                    submitted_at, reviewed_at)
                SELECT organizer_id, staff_account_id, 'NEW', 'APPROVED', 'GROUP', ?, '010-2345-6789', 'saebyeok@example.com', '소극장 정기공연',
                    'NON_BUSINESS', '국민은행', '123456-78-901234', '박정훈', now() - interval '30 days', now() - interval '29 days'
                FROM staff_membership WHERE organizer_id = ? AND role = 'OWNER'""", organizerName, organizerId);
    }

    private String path(String action) {
        return "/api/admin/organizers/" + organizerId + "/suspension" + action;
    }

    /** 운영진에게 간 메일 가운데 그 글이 있는 것을 기다린다. */
    private void awaitMail(String text) {
        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> assertThat(Mockito.mockingDetails(emailSendPort).getInvocations().stream()
                .map(call -> ((EmailMessage) call.getArgument(0)).body())).anyMatch(body -> body.contains(text)));
    }
}
