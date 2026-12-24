package com.ticketon.api.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.ticketon.api.booking.BoughtTicketsTestSupport;
import com.ticketon.domain.notification.EmailMessage;
import com.ticketon.application.notification.port.out.EmailSendPort;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;

/** 신고 접수부터 수정 요청, 페이지 내리기까지(#118 #119 #120 완료 조건). Docker가 없는 환경에서는 건너뛴다. */
@DisplayName("신고 처리 (진짜 PostgreSQL · 실제 서버)")
class EventReportIntegrationTest extends BoughtTicketsTestSupport {

    @Container
    @ServiceConnection
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    @MockitoSpyBean
    private EmailSendPort emailSendPort;

    @Test
    @DisplayName("신고는 행사마다 묶여 처리 목록에 쌓이고, 신고자에게만 접수와 결과 한 줄이 간다")
    void reported() throws Exception {
        openSales();
        Browser seoyeon = audience();
        Browser minjae = audience();

        new Browser().send("POST", reportsPath(), report("SUSPECTED_FRAUD", null), 401);
        seoyeon.send("POST", reportsPath(), report("PERFORMER_CHANGE", "주연이 바뀌었는데 안내가 없습니다"), 204);
        minjae.send("POST", reportsPath(), report("SUSPECTED_FRAUD", null), 204);
        assertThat(codeOf(seoyeon.send("POST", reportsPath(), report("PERFORMER_CHANGE", null), 409))).isEqualTo("EVENT_REPORT_ALREADY_RECEIVED");

        Browser admin = admin();
        JsonNode work = workOf(admin, "EVENT_REPORT", eventId);
        assertThat(work.get("title").asString()).isEqualTo("새벽의 끝 · 신고 2건");
        assertThat(work.get("dueDate").asString()).isEqualTo("2027-05-08");
        JsonNode review = admin.send("GET", reviewPath(), null, 200);
        assertThat(review.get("reports").valueStream().map(report -> report.get("reason").asString()))
                .containsExactly("PERFORMER_CHANGE", "SUSPECTED_FRAUD");
        assertThat(review.get("changes")).as("판매를 시작할 때의 첫 버전은 바뀐 것이 아니다").isEmpty();
        assertThat(review.get("correctable").asBoolean()).isTrue();

        admin.send("POST", reviewPath() + "/closing", Map.of("result", "NO_PROBLEM_FOUND"), 204);

        awaitMails("REPORT_RESOLVED", 2);
        assertThat(audienceMails("REPORT_RESOLVED")).allMatch(body -> body.contains("문제를 찾지 못했습니다."));
        assertThat(audienceMails("REPORT_RECEIVED")).hasSize(2);
        assertThat(organizerMails()).as("주최자에게는 접수를 알리지 않는다").isEmpty();
        assertThat(workOf(admin, "EVENT_REPORT", eventId)).isNull();
        assertThat(codeOf(admin.send("GET", reviewPath(), null, 404))).isEqualTo("EVENT_REPORT_NOT_FOUND");
        seoyeon.send("POST", reportsPath(), report("PERFORMER_CHANGE", null), 204);
    }

    @Test
    @DisplayName("공개하지 않은 행사와 사유 없는 신고는 받지 않는다")
    void reportRefused() throws Exception {
        Browser seoyeon = audience();
        assertThat(codeOf(seoyeon.send("POST", reportsPath(), report("SUSPECTED_FRAUD", null), 404))).isEqualTo("EVENT_NOT_FOUND");
        openSales();
        seoyeon.send("POST", reportsPath(), new HashMap<>(Map.of("content", "사유 없음")), 400);
    }

    @Test
    @DisplayName("수정 요청은 주최 화면에 뜨고, [수정 완료]를 누르면 관리자가 앞뒤를 보고 다시 요청하거나 끝낸다")
    void corrected() throws Exception {
        openSales();
        audience().send("POST", reportsPath(), report("INAPPROPRIATE_CONTENT", "소개에 전화번호가 있어요"), 204);
        Browser admin = admin();

        admin.send("POST", "/api/admin/events/" + eventId + "/corrections",
                Map.of("target", "INTRODUCTION", "content", "소개에 적힌 개인 전화번호를 지워 주세요."), 204);

        assertThat(organizerMails()).singleElement().asString().contains("소개에 적힌 개인 전화번호를 지워 주세요.");
        awaitMails("REPORT_RESOLVED", 1);
        assertThat(audienceMails("REPORT_RESOLVED")).singleElement().asString().contains("조치했습니다.").doesNotContain("수정");
        JsonNode asked = junghoon.send("GET", eventPath + "/corrections", null, 200).get("corrections").get(0);
        assertThat(asked.get("dueDate").asString()).as("기본 기한은 3일").isEqualTo(LocalDate.now(ZoneId.of("Asia/Seoul")).plusDays(3).toString());
        long correction = asked.get("correctionId").asLong();
        assertThat(workOf(admin, "EVENT_CORRECTION", correction)).as("고치기를 기다리는 동안은 관리자의 일이 아니다").isNull();
        jdbcTemplate.update("UPDATE event_correction_request SET due_date = due_date - 4 WHERE id = ?", correction);
        assertThat(workOf(admin, "EVENT_CORRECTION", correction).get("highlighted").asBoolean()).as("기한이 지나면 강조한다").isTrue();

        changeIntroduction("번호를 지운 소개입니다.");
        junghoon.send("POST", eventPath + "/corrections/" + correction + "/fix", null, 204);

        assertThat(codeOf(junghoon.send("POST", eventPath + "/corrections/" + correction + "/fix", null, 409))).isEqualTo("CORRECTION_NOT_AWAITED");
        JsonNode work = workOf(admin, "EVENT_CORRECTION", correction);
        assertThat(work.get("title").asString()).isEqualTo("새벽의 끝 · 소개 수정 완료");
        assertThat(work.get("highlighted").asBoolean()).isFalse();
        JsonNode change = admin.send("GET", correctionPath(correction), null, 200).get("changes").get(0);
        assertThat(change.get("before").asString()).isEqualTo("극단 새벽의 신작입니다.");
        assertThat(change.get("after").asString()).isEqualTo("번호를 지운 소개입니다.");

        admin.send("POST", correctionPath(correction) + "/request-again", Map.of("content", "공지에도 남아 있습니다."), 204);
        long again = junghoon.send("GET", eventPath + "/corrections", null, 200).get("corrections").get(0).get("correctionId").asLong();
        assertThat(again).isNotEqualTo(correction);
        junghoon.send("POST", eventPath + "/corrections/" + again + "/fix", null, 204);
        admin.send("POST", correctionPath(again) + "/confirmation", null, 204);

        assertThat(junghoon.send("GET", eventPath + "/corrections", null, 200).get("corrections")).isEmpty();
        assertThat(workOf(admin, "EVENT_CORRECTION", again)).isNull();
        assertThat(codeOf(admin.send("POST", correctionPath(again) + "/confirmation", null, 409))).isEqualTo("CORRECTION_ALREADY_CLOSED");
    }

    @Test
    @DisplayName("페이지를 내리면 판매가 멈추고 목록과 상세에서 사라지지만 티켓은 유효하다. 다시 올려도 판매는 주최자가 연다")
    void takenDown() throws Exception {
        openSales();
        Browser seoyeon = audience();
        long booking = buy(seoyeon, holdSeats(seoyeon, 1));
        seoyeon.send("POST", reportsPath(), report("FALSE_INFORMATION", null), 204);
        Browser admin = admin();
        String page = "/api/admin/events/" + eventId + "/page";

        admin.send("POST", page + "/takedown", Map.of("reason", "다른 단체의 포스터를 썼습니다."), 204);

        assertThat(publicPage(404).get("message").asString()).isEqualTo("운영 정책에 따라 비공개 처리된 행사입니다");
        assertThat(listedTitles()).doesNotContain(publicAddress);
        assertThat(junghoon.send("GET", eventPath + "/sales", null, 200).get("status").asString()).isEqualTo("SALES_PAUSED");
        assertThat(codeOf(junghoon.send("POST", eventPath + "/sales/resume", null, 409))).isEqualTo("SALES_HELD_BY_ADMIN");
        awaitMails("EVENT_PAGE_TAKEN_DOWN", 1);
        assertThat(audienceMails("EVENT_PAGE_TAKEN_DOWN")).singleElement().asString().contains("예매는 그대로 유효합니다");
        assertThat(organizerMails()).singleElement().asString().contains("다른 단체의 포스터를 썼습니다.");
        assertThat(count("SELECT count(*) FROM ticket WHERE event_id = ? AND cancelled_at IS NULL")).isEqualTo(1);
        seoyeon.send("GET", "/api/audience/bookings/" + booking + "/payment-history", null, 200);
        assertThat(workOf(admin, "EVENT_REPORT", eventId)).as("조치하면 신고도 닫힌다").isNull();
        assertThat(codeOf(admin.send("POST", page + "/takedown", Map.of("reason", "또"), 409))).isEqualTo("EVENT_PAGE_ALREADY_TAKEN_DOWN");

        admin.send("POST", page + "/restoration", null, 204);

        assertThat(publicPage(200).get("title").asString()).isEqualTo("새벽의 끝");
        assertThat(junghoon.send("GET", eventPath + "/sales", null, 200).get("status").asString()).as("저절로 열리지 않는다")
                .isEqualTo("SALES_PAUSED");
        assertThat(organizerMails()).anyMatch(body -> body.contains("판매를 재개할 수 있습니다"));
        assertThat(junghoon.send("POST", eventPath + "/sales/resume", null, 200).get("status").asString()).isEqualTo("ON_SALE");
        assertThat(codeOf(admin.send("POST", page + "/restoration", null, 409))).isEqualTo("EVENT_PAGE_NOT_TAKEN_DOWN");
        assertThat(jdbcTemplate.queryForList("SELECT operation_kind FROM admin_operation_record WHERE target_id = ? AND target_kind = 'EVENT' "
                + "ORDER BY id", String.class, eventId)).containsExactly("TAKE_DOWN_EVENT_PAGE", "RESTORE_EVENT_PAGE");
    }

    private void changeIntroduction(String introduction) throws Exception {
        junghoon.send("PUT", eventPath + "/basic-information?changeNotice=DO_NOT_NOTIFY", Map.of("title", "새벽의 끝", "type", "PERFORMANCE", "categoryName", "연극",
                "introduction", introduction, "venueName", "새벽 소극장", "venueAddress", "서울특별시 종로구 대학로 1"), 200);
    }

    private JsonNode publicPage(int expectedStatus) throws Exception {
        return new Browser().send("GET", "/api/public/events/" + publicAddress, null, expectedStatus);
    }

    private List<String> listedTitles() throws Exception {
        return new Browser().send("GET", "/api/public/events", null, 200).get("events").valueStream()
                .map(event -> event.get("publicAddress").asString()).toList();
    }

    private String reportsPath() {
        return "/api/audience/events/" + publicAddress + "/reports";
    }

    private String reviewPath() {
        return "/api/admin/events/" + eventId + "/reports";
    }

    private static String correctionPath(long correctionId) {
        return "/api/admin/event-corrections/" + correctionId;
    }

    private static Map<String, Object> report(String reason, String content) {
        Map<String, Object> report = new HashMap<>(Map.of("reason", reason));
        report.put("content", content);
        return report;
    }

    private static JsonNode workOf(Browser admin, String kind, long targetId) throws Exception {
        return admin.send("GET", "/api/admin/work-queue", null, 200).get("items").valueStream()
                .filter(item -> item.get("kind").asString().equals(kind) && item.get("targetId").asLong() == targetId)
                .findFirst().orElse(null);
    }

    private static String codeOf(JsonNode error) {
        return error.get("code").asString();
    }

    private void awaitMails(String kind, int expected) {
        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> assertThat(audienceMails(kind)).hasSize(expected));
    }

    /** 이 행사를 신고했거나 예매한 관객이 받은 알림. */
    private List<String> audienceMails(String kind) {
        return jdbcTemplate.queryForList("""
                SELECT body FROM audience_notification_inbox WHERE kind = ? AND audience_account_id IN
                    (SELECT audience_account_id FROM booking WHERE event_id = ? UNION SELECT audience_account_id FROM event_report
                     WHERE event_id = ?)""", String.class, kind, eventId, eventId);
    }

    /** 이 시험에서 주최자에게 나간 메일의 본문. */
    private List<String> organizerMails() {
        return Mockito.mockingDetails(emailSendPort).getInvocations().stream().map(call -> (EmailMessage) call.getArgument(0))
                .filter(mail -> mail.subject().value().startsWith("[주최]")).map(EmailMessage::body).toList();
    }
}
