package com.ticketon.api.eventchange;

import static org.assertj.core.api.Assertions.assertThat;

import com.ticketon.common.KoreanTime;
import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;

@DisplayName("정산과 미수금 (진짜 PostgreSQL · 실제 서버)")
class SettlementIntegrationTest extends EventChangeTestSupport {

    private static final String ACCOUNT_NUMBER = "110-123-456789";

    @Container
    @ServiceConnection
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    private Browser admin;

    @BeforeEach
    void registerAccount() throws Exception {
        jdbcTemplate.update("""
                UPDATE organizer SET business_status = 'NON_BUSINESS', settlement_bank_name = '새벽은행', settlement_account_number = ?,
                    settlement_account_holder = '박정훈'
                WHERE id = (SELECT organizer_id FROM event WHERE id = ?)""", ACCOUNT_NUMBER, eventId);
        admin = admin();
    }

    private JsonNode settlement() throws Exception {
        return junghoon.send("GET", eventPath + "/settlement", null, 200);
    }

    private String completion(long id) {
        return "/api/admin/settlements/" + id;
    }

    private static Map<String, Object> seen(long balance) {
        return Map.of("balance", balance, "accountNumber", ACCOUNT_NUMBER);
    }

    /** 마지막 회차가 어제 끝난 행사로 만든다. */
    private void organizerStatus(String status) {
        jdbcTemplate.update("UPDATE organizer SET status = ? WHERE id = (SELECT organizer_id FROM event WHERE id = ?)", status, eventId);
    }

    private void endEvent() {
        jdbcTemplate.update("UPDATE event SET status = 'ENDED', ended_at = now() - interval '1 day' WHERE id = ?", eventId);
    }

    private static List<String> deductionsOf(JsonNode settlement) {
        return settlement.get("deductions").valueStream().map(line -> line.get("cause").asString() + line.get("dates").valueStream()
                .map(JsonNode::asString).toList() + " " + line.get("ticketCount").asInt() + "장 " + line.get("amount").asLong()).toList();
    }

    private List<Long> receivableWork() throws Exception {
        List<Long> ofOrganizer = jdbcTemplate.queryForList("""
                SELECT id FROM organizer_receivable WHERE organizer_id = (SELECT organizer_id FROM event WHERE id = ?)""", Long.class, eventId);
        return admin.send("GET", "/api/admin/work-queue", null, 200).get("items").valueStream()
                .filter(item -> item.get("kind").asString().equals("RECEIVABLE_PAYMENT") && ofOrganizer.contains(item.get("targetId").asLong()))
                .map(item -> item.get("targetId").asLong()).toList();
    }

    @Test
    @DisplayName("회차 하나를 취소하면 정산에 배상 줄이 따로 보인다. 판매액은 회차와 구역으로 나뉘고 묶음권은 그날 몫으로 든다")
    void compensationLine() throws Exception {
        long bundle = sellBundle();
        openSales();
        Browser seoyeon = audience();
        buySeats(seoyeon, 2);
        buyStanding(seoyeon, sunday, 1);
        buyBundle(audience(), bundle, 1);
        gatewayRefunds();
        junghoon.send("POST", sessionPath(saturday, "cancellation"), organizerCause(), 200);

        JsonNode before = settlement();
        assertThat(before.get("state").asString()).isEqualTo("BEFORE_END");
        assertThat(before.get("dueDate").asString()).as("5월 9일 일요일부터 영업일 7일").isEqualTo("2027-05-19");
        assertThat(before.get("soldTickets").asInt()).isEqualTo(4);
        JsonNode amounts = before.get("amounts");
        assertThat(amounts.get("sales").asLong()).isEqualTo(184_000);
        assertThat(amounts.get("refunds").asLong()).isEqualTo(127_000);
        assertThat(amounts.get("netSales").asLong()).isEqualTo(57_000);
        assertThat(amounts.get("compensation").asLong()).isEqualTo(12_700);
        assertThat(amounts.get("balance").asLong()).isEqualTo(44_300);
        assertThat(deductionsOf(before)).containsExactly("SESSION_CANCELLED[2027-05-08] 3장 12700");
        assertThat(before.get("sessions").valueStream().map(session -> session.get("date").asString() + " " + session.get("cancelled").asBoolean()
                + session.get("zones").valueStream().map(zone -> zone.get("name").asString() + " " + zone.get("ticketCount").asInt() + " "
                        + zone.get("amount").asLong()).toList())).containsExactly(
                                "2027-05-08 true[R석 2 100000, 스탠딩 1 27000]", "2027-05-09 false[스탠딩 2 57000]");
        assertThat(codeOf(admin.send("GET", completion(eventId), null, 404))).isEqualTo("EVENT_NOT_FOUND");
        assertThat(codeOf(admin.send("POST", completion(eventId) + "/completion", seen(44_300), 409))).isEqualTo("SETTLEMENT_NOT_AVAILABLE");

        endEvent();
        assertThat(settlement().get("state").asString()).isEqualTo("PENDING");
        JsonNode review = admin.send("GET", completion(eventId), null, 200);
        assertThat(review.get("account").get("accountNumber").asString()).isEqualTo(ACCOUNT_NUMBER);
        assertThat(admin.send("GET", "/api/admin/settlements", null, 200).get("items").valueStream()
                .filter(item -> item.get("eventId").asLong() == eventId)).singleElement()
                .satisfies(item -> assertThat(item.get("balance").asLong()).isEqualTo(44_300));

        assertThat(codeOf(admin.send("POST", completion(eventId) + "/completion", seen(44_301), 409))).isEqualTo("SETTLEMENT_CHANGED");
        assertThat(codeOf(admin.send("POST", completion(eventId) + "/completion",
                Map.of("balance", 44_300, "accountNumber", "999"), 409))).isEqualTo("SETTLEMENT_CHANGED");
        assertThat(eventStatus()).isEqualTo("ENDED");
        organizerStatus("PERMANENTLY_SUSPENDED");
        assertThat(admin.send("GET", completion(eventId), null, 200).get("held").asBoolean()).isTrue();
        assertThat(codeOf(admin.send("POST", completion(eventId) + "/completion", seen(44_300), 409))).isEqualTo("SETTLEMENT_HELD");
        organizerStatus("ACTIVE");
        List<HttpResponse<String>> together = atOnce(
                () -> admin.exchange("POST", completion(eventId) + "/completion", seen(44_300)),
                () -> admin.exchange("POST", completion(eventId) + "/completion", seen(44_300)));
        assertThat(together).extracting(HttpResponse::statusCode).containsExactlyInAnyOrder(204, 409);
        assertThat(eventStatus()).isEqualTo("SETTLED");
        jdbcTemplate.update("UPDATE organizer SET settlement_account_number = '바뀐 계좌' WHERE id = (SELECT organizer_id FROM event WHERE id = ?)",
                eventId);
        assertThat(admin.send("GET", completion(eventId), null, 200).get("account").get("accountNumber").asString())
                .as("마친 정산의 계좌는 그대로").isEqualTo(ACCOUNT_NUMBER);
        assertThat(settlement().get("state").asString()).isEqualTo("COMPLETED");
        assertThat(settlement().get("completedAt").isNull()).isFalse();
        assertThat(jdbcTemplate.queryForList("SELECT summary FROM admin_operation_record WHERE operation_kind = 'COMPLETE_SETTLEMENT' AND target_id = ?",
                String.class, eventId)).singleElement().asString().endsWith("새벽의 끝 · 44,300원");
        assertThat(jdbcTemplate.queryForList("""
                SELECT count(*) FROM notification_send_record WHERE kind = 'SETTLEMENT_COMPLETED'""", Long.class).getFirst()).isPositive();
        assertThat(codeOf(audience().send("GET", eventPath + "/settlement", null, 401))).isEqualTo("UNAUTHENTICATED");
    }

    @Test
    @DisplayName("불가항력 확인 전에는 완료할 수 없다. 전원 환불한 행사의 마이너스는 미수금이 되고, 다음 정산에서 빠지거나 납부를 확인하면 없어진다")
    void receivable() throws Exception {
        openSales();
        buySeats(audience(), 2);
        gatewayRefunds();
        Map<String, Object> cancellation = new HashMap<>(forceMajeure());
        junghoon.send("POST", eventPath + "/cancellation", cancellation, 200);
        assertThat(eventStatus()).isEqualTo("CANCELLED");
        assertThat(settlement().get("compensationUndecided").asBoolean()).isTrue();
        assertThat(codeOf(admin.send("POST", completion(eventId) + "/completion", seen(0), 409))).isEqualTo("COMPENSATION_UNDECIDED");
        long cancellationId = count("SELECT id FROM organizer_cancellation WHERE event_id = ?");
        admin.send("POST", "/api/admin/force-majeure-reviews/" + cancellationId + "/payment", null, 204);

        assertThat(settlement().get("amounts").get("balance").asLong()).isEqualTo(-10_000);
        assertThat(deductionsOf(settlement())).containsExactly("EVENT_CANCELLED[2027-05-08] 2장 10000");
        admin.send("POST", completion(eventId) + "/completion", seen(-10_000), 204);
        assertThat(eventStatus()).isEqualTo("SETTLED");
        assertThat(settlement().get("openReceivable").asLong()).isEqualTo(10_000);
        long receivableId = receivableWork().getFirst();
        JsonNode review = admin.send("GET", "/api/admin/receivables/" + receivableId, null, 200);
        assertThat(review.get("amount").asLong()).isEqualTo(10_000);
        assertThat(review.get("eventCancelled").asBoolean()).isTrue();

        long nextEvent = copyAsEnded();
        JsonNode next = admin.send("GET", completion(nextEvent), null, 200);
        assertThat(next.get("amounts").get("previousReceivable").asLong()).isEqualTo(10_000);
        admin.send("POST", completion(nextEvent) + "/completion", seen(-10_000), 204);
        assertThat(admin.send("GET", "/api/admin/receivables/" + receivableId, null, 200).get("status").asString()).isEqualTo("DEDUCTED");

        long left = receivableWork().getFirst();
        assertThat(left).isNotEqualTo(receivableId);
        String confirmation = "/api/admin/receivables/" + left + "/payment-confirmation";
        LocalDate today = LocalDate.now(KoreanTime.ZONE);
        assertThat(codeOf(admin.send("POST", confirmation, Map.of("paidOn", today.plusDays(1).toString()), 409)))
                .isEqualTo("RECEIVABLE_PAID_ON_OUT_OF_RANGE");
        admin.send("POST", confirmation, Map.of("paidOn", today.toString()), 204);
        assertThat(codeOf(admin.send("POST", confirmation, Map.of("paidOn", today.toString()), 409))).isEqualTo("RECEIVABLE_ALREADY_CLOSED");
        assertThat(receivableWork()).isEmpty();
        assertThat(settlement().get("openReceivable").asLong()).isZero();
        assertThat(codeOf(admin.send("GET", "/api/admin/receivables/999999999", null, 404))).isEqualTo("RECEIVABLE_NOT_FOUND");
    }

    /** 같은 주최자의, 판 티켓 없이 끝난 다른 행사. */
    private long copyAsEnded() throws Exception {
        long copied = junghoon.send("POST", eventPath + "/duplication", Map.of(), 201).get("eventId").asLong();
        jdbcTemplate.update("UPDATE event SET status = 'ENDED', ended_at = now() - interval '1 day' WHERE id = ?", copied);
        return copied;
    }

    @Test
    @DisplayName("늦게 시작해 돌려준 10%는 지연 환급 줄로 빠진다")
    void delayRefundLine() throws Exception {
        openSales();
        long booking = buySeats(audience(), 2);
        gatewayRefunds();
        String day = LocalDate.now(KoreanTime.ZONE).minusDays(3).toString();
        moveTo(saturday, day);
        enter(booking, saturday, 2);
        junghoon.send("POST", sessionPath(saturday, "delay"), Map.of("actualStart", day + "T19:45:00+09:00"), 200);

        assertThat(settlement().get("amounts").get("delayRefund").asLong()).isEqualTo(10_000);
        assertThat(deductionsOf(settlement())).containsExactly("PERFORMANCE_DELAY[" + day + "] 2장 10000");
    }
}
