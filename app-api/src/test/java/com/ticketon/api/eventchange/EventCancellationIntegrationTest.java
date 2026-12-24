package com.ticketon.api.eventchange;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;

import com.ticketon.domain.payment.PaymentCancelRequest;
import com.ticketon.domain.pricing.Money;
import java.time.Duration;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;

/** 회차 취소 · 행사 취소 · 공연 중단을 화면부터 환불 · 알림까지 돌린다(#97 #98 #99 #100). Docker가 없는 환경에서는 건너뛴다. */
@DisplayName("회차 취소 · 행사 취소 · 공연 중단 (진짜 PostgreSQL · 실제 서버)")
class EventCancellationIntegrationTest extends EventChangeTestSupport {

    @Container
    @ServiceConnection
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    @Test
    @DisplayName("토요일 취소 — 좌석 3장은 전액과 10%, 2일권 2장은 그날 몫과 10%, 초대권은 메일 하나와 직접 알려야 할 하나")
    void cancelSession() throws Exception {
        long bundle = sellBundle();
        junghoon.send("PUT", eventPath + "/staff-seats/exclusion", Map.of("seatIds", seats.subList(6, 8), "excluded", true), 200);
        openSales();
        Browser seoyeon = audience();
        Browser dohyun = audience();
        long seatBooking = buySeats(seoyeon, 3);
        long bundleBooking = buyBundle(dohyun, bundle, 2);
        invite(seats.get(6), Map.of("delivery", "EMAIL"), "critic-cancel@example.com");
        invite(seats.get(7), Map.of("delivery", "COPY_LINK"), null);
        gatewayRefunds();

        JsonNode preview = junghoon.send("GET", sessionPath(saturday, "cancellation"), null, 200);
        assertThat(preview.get("startTime").asString()).isEqualTo("19:00");
        assertThat(preview.get("impact").get("bookers").asInt()).isEqualTo(2);
        assertThat(preview.get("impact").get("tickets").asInt()).isEqualTo(5);
        assertThat(preview.get("impact").get("invitationTickets").asInt()).isEqualTo(2);
        assertThat(preview.get("impact").get("refundAmount").asLong()).isEqualTo(204_000);
        assertThat(preview.get("impact").get("compensation").asLong()).isEqualTo(20_400);
        assertThat(preview.get("impact").get("refundLines").valueStream().map(JsonNode::toString)).containsExactly(
                "{\"zoneName\":\"R석\",\"count\":3,\"unitAmount\":50000,\"total\":150000}",
                "{\"zoneName\":\"스탠딩\",\"count\":2,\"unitAmount\":27000,\"total\":54000}");
        assertThat(preview.get("remainingElsewhere").asInt()).isEqualTo(7);
        assertThat(preview.get("everyoneCanMove").asBoolean()).isTrue();
        assertThat(preview.get("outcome").asString()).isEqualTo("SESSIONS_REMAIN");

        JsonNode result = junghoon.send("POST", sessionPath(saturday, "cancellation"), organizerCause(), 200);

        assertThat(result.get("eventStatus").asString()).isEqualTo("ON_SALE");
        assertThat(result.get("tickets").asInt()).isEqualTo(5);
        assertThat(result.get("refundAmount").asLong()).isEqualTo(204_000);
        assertThat(result.get("compensationHeld").asBoolean()).isFalse();
        assertThat(linesOf(history(seoyeon, seatBooking))).containsExactly("PAYMENT 150000", "REFUND 150000", "COMPENSATION 15000");
        assertThat(linesOf(history(dohyun, bundleBooking))).containsExactly("PAYMENT 108000", "REFUND 54000", "COMPENSATION 5400");
        assertThat(liveTickets(seatBooking)).isZero();
        assertThat(liveTickets(bundleBooking)).isEqualTo(2);
        ArgumentCaptor<PaymentCancelRequest> refunds = ArgumentCaptor.forClass(PaymentCancelRequest.class);
        verify(paymentGatewayPort, timeout(10_000).times(2)).cancel(refunds.capture());
        assertThat(refunds.getAllValues()).extracting(PaymentCancelRequest::amount)
                .containsExactlyInAnyOrder(Money.of(150_000), Money.of(54_000));
        awaitNotices("SESSION_CANCELLED", 2);
        assertThat(notices("SESSION_CANCELLED")).allMatch(body -> body.contains("다른 회차 예매하기: ") && body.contains("배상 금액: "));
        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> {
            assertThat(jdbcTemplate.queryForObject("""
                    SELECT count(*) FROM notification_send_record WHERE kind = 'SESSION_CANCELLED' AND recipient_address = 'critic-cancel@example.com'""",
                    Long.class)).isEqualTo(1);
            assertThat(count("""
                    SELECT count(*) FROM invitation_direct_notice JOIN invitation ON invitation.id = invitation_id
                    WHERE event_id = ?""")).isEqualTo(1);
        });
        assertThat(jdbcTemplate.queryForMap("""
                SELECT reason, cause, initiator, compensation_decision FROM organizer_cancellation WHERE event_id = ?""", eventId).values())
                .containsExactlyInAnyOrder("SESSION_CANCELLED", "ORGANIZER_CIRCUMSTANCES", "ORGANIZER", "NOTHING_HELD");
        assertThat(operations().getFirst()).isEqualTo("회차 취소: 5월 8일(토) 19:00 (주최자 사정)");
        assertThat(codeOf(junghoon.send("GET", sessionPath(saturday, "cancellation"), null, 409))).isEqualTo("SESSION_ALREADY_CANCELLED");
        assertThat(codeOf(audience().send("POST", holdsPath(), Map.of("sessionIds", List.of(saturday)), 409))).isEqualTo("SESSION_CANCELLED");
    }

    @Test
    @DisplayName("행사명이 다르거나, 까닭 없는 불가항력이거나, 소유자가 아니거나, 시작한 회차면 막는다")
    void refused() throws Exception {
        openSales();
        Map<String, Object> wrongTitle = organizerCause();
        wrongTitle.put("eventTitle", "저녁의 끝");
        assertThat(codeOf(junghoon.send("POST", sessionPath(saturday, "cancellation"), wrongTitle, 409))).isEqualTo("EVENT_TITLE_MISMATCH");
        Map<String, Object> unexplained = forceMajeure();
        unexplained.remove("explanation");
        assertThat(codeOf(junghoon.send("POST", sessionPath(saturday, "cancellation"), unexplained, 409)))
                .isEqualTo("FORCE_MAJEURE_EXPLANATION_REQUIRED");

        handOverOwnership();
        for (String path : List.of(sessionPath(saturday, "cancellation"), eventPath + "/cancellation", sessionPath(saturday, "interruption"))) {
            assertThat(codeOf(junghoon.send("GET", path, null, 403))).isEqualTo("OWNER_ONLY_ACTION");
        }
        assertThat(codeOf(junghoon.send("POST", sessionPath(saturday, "cancellation"), organizerCause(), 403))).isEqualTo("OWNER_ONLY_ACTION");
        verify(paymentGatewayPort, never()).cancel(any());
        assertThat(count("SELECT count(*) FROM organizer_cancellation WHERE event_id = ?")).isZero();
    }

    @Test
    @DisplayName("시작한 회차는 취소하지 못한다")
    void started() throws Exception {
        openSales();
        moveTo(saturday, "2026-05-08");
        assertThat(codeOf(junghoon.send("POST", sessionPath(saturday, "cancellation"), organizerCause(), 409))).isEqualTo("SESSION_ALREADY_STARTED");
    }

    @Test
    @DisplayName("하나 남은 회차를 취소하면 공연한 회차가 있으면 행사 종료, 없으면 취소됨")
    void lastSession() throws Exception {
        openSales();
        moveTo(saturday, "2026-05-08");
        JsonNode preview = junghoon.send("GET", sessionPath(sunday, "cancellation"), null, 200);
        assertThat(preview.get("outcome").asString()).isEqualTo("EVENT_ENDS");

        assertThat(junghoon.send("POST", sessionPath(sunday, "cancellation"), organizerCause(), 200).get("eventStatus").asString())
                .isEqualTo("ENDED");

        createPlay();
        openSales();
        junghoon.send("POST", sessionPath(saturday, "cancellation"), organizerCause(), 200);
        assertThat(junghoon.send("GET", sessionPath(sunday, "cancellation"), null, 200).get("outcome").asString()).isEqualTo("EVENT_CANCELLED");
        assertThat(junghoon.send("POST", sessionPath(sunday, "cancellation"), organizerCause(), 200).get("eventStatus").asString())
                .isEqualTo("CANCELLED");
    }

    @Test
    @DisplayName("행사 취소 — 공연한 토요일은 그대로 두고 일요일 예매만 환불한다")
    void cancelEventAfterFirstSession() throws Exception {
        long bundle = sellBundle();
        openSales();
        Browser seoyeon = audience();
        long played = buyStanding(seoyeon, saturday, 1);
        long upcoming = buyStanding(seoyeon, sunday, 1);
        Browser dohyun = audience();
        long bundled = buyBundle(dohyun, bundle, 1);
        moveTo(saturday, "2026-05-08");
        gatewayRefunds();

        JsonNode preview = junghoon.send("GET", eventPath + "/cancellation", null, 200);
        assertThat(preview.get("cancelledSessions").asInt()).isEqualTo(1);
        assertThat(preview.get("performedSessions").asInt()).isEqualTo(1);
        assertThat(preview.get("impact").get("bookers").asInt()).isEqualTo(2);
        assertThat(preview.get("outcome").asString()).isEqualTo("EVENT_ENDS");
        JsonNode result = junghoon.send("POST", eventPath + "/cancellation", organizerCause(), 200);

        assertThat(result.get("eventStatus").asString()).isEqualTo("ENDED");
        assertThat(linesOf(history(seoyeon, played))).containsExactly("PAYMENT 30000");
        assertThat(linesOf(history(seoyeon, upcoming))).containsExactly("PAYMENT 30000", "REFUND 30000", "COMPENSATION 3000");
        assertThat(linesOf(history(dohyun, bundled))).containsExactly("PAYMENT 54000", "REFUND 27000", "COMPENSATION 2700");
        awaitNotices("EVENT_CANCELLED", 2);
        assertThat(codeOf(junghoon.send("GET", eventPath + "/cancellation", null, 409))).isEqualTo("NO_SESSION_TO_CANCEL");
    }

    @Test
    @DisplayName("공연 전 행사 취소 — 2일권까지 모두 취소되고 취소됨이 된다. 불가항력이면 배상은 보류하고 관객에게 확인 중이라고 보인다")
    void cancelWholeEventByForceMajeure() throws Exception {
        long bundle = sellBundle();
        openSales();
        Browser seoyeon = audience();
        long bundled = buyBundle(seoyeon, bundle, 1);
        gatewayRefunds();

        JsonNode result = junghoon.send("POST", eventPath + "/cancellation", forceMajeure(), 200);

        assertThat(result.get("eventStatus").asString()).isEqualTo("CANCELLED");
        assertThat(result.get("compensationHeld").asBoolean()).isTrue();
        assertThat(result.get("compensation").asLong()).isEqualTo(5_400);
        assertThat(liveTickets(bundled)).isZero();
        JsonNode history = history(seoyeon, bundled);
        assertThat(linesOf(history)).containsExactly("PAYMENT 54000", "REFUND 54000");
        assertThat(history.get("heldCompensation").asLong()).isEqualTo(5_400);
        awaitNotices("EVENT_CANCELLED", 1);
        assertThat(notices("EVENT_CANCELLED").getFirst()).contains("배상 여부는 확인 후 알려드립니다.").doesNotContain("배상 금액");
    }

    @Test
    @DisplayName("공연 중단 — 2시간 중 40분이면 전원 환불하고 배상한다. 70분이면 거절하고, 두 번 처리하지 않고, 더 팔지 않는다")
    void interruption() throws Exception {
        openSales();
        Browser seoyeon = audience();
        long booking = buySeats(seoyeon, 2);
        assertThat(codeOf(junghoon.send("GET", sessionPath(saturday, "interruption"), null, 409))).isEqualTo("SESSION_NOT_STARTED");
        String day = LocalDate.now().minusDays(3).toString();
        moveTo(saturday, day);
        gatewayRefunds();

        JsonNode preview = junghoon.send("GET", sessionPath(saturday, "interruption"), null, 200);
        assertThat(preview.get("refundableUntil").asString()).isEqualTo(day + "T20:00:00+09:00");
        assertThat(preview.get("impact").get("refundAmount").asLong()).isEqualTo(100_000);
        assertThat(codeOf(junghoon.send("POST", sessionPath(saturday, "interruption"), stoppedAt(day + "T20:10:00+09:00"), 409)))
                .isEqualTo("INTERRUPTION_AFTER_HALF");
        junghoon.send("POST", sessionPath(saturday, "interruption"), stoppedAt(day + "T19:40:00+09:00"), 200);

        assertThat(linesOf(history(seoyeon, booking))).containsExactly("PAYMENT 100000", "REFUND 100000", "COMPENSATION 10000");
        assertThat(jdbcTemplate.queryForObject("SELECT cancelled_at IS NULL AND stopped_at IS NOT NULL FROM event_session WHERE id = ?",
                Boolean.class, saturday)).isTrue();
        awaitNotices("PERFORMANCE_INTERRUPTED", 1);
        assertThat(codeOf(junghoon.send("POST", sessionPath(saturday, "interruption"), stoppedAt(day + "T19:40:00+09:00"), 409)))
                .isEqualTo("INTERRUPTION_ALREADY_HANDLED");
        jdbcTemplate.update("UPDATE event SET status = 'SETTLED' WHERE id = ?", eventId);
        assertThat(codeOf(junghoon.send("GET", sessionPath(saturday, "interruption"), null, 409))).isEqualTo("EVENT_ALREADY_SETTLED");
    }

    @Test
    @DisplayName("결제하는 사이 회차가 취소되면 표를 주지 않고 전액 돌려준다")
    void paidWhileCancelling() throws Exception {
        openSales();
        Browser seoyeon = audience();
        JsonNode payment = requestPayment(seoyeon, holdSeats(seoyeon, 1), null, 201);
        junghoon.send("POST", sessionPath(saturday, "cancellation"), organizerCause(), 200);
        gatewayApproves();
        gatewayRefunds();

        assertThat(approve(seoyeon, payment, 200).get("refundedForError").asBoolean()).isTrue();

        verify(paymentGatewayPort).cancel(any());
        assertThat(count("SELECT count(*) FROM ticket WHERE event_id = ? AND cancelled_at IS NULL")).isZero();
    }

    private static Map<String, Object> stoppedAt(String time) {
        Map<String, Object> request = organizerCause();
        request.remove("eventTitle");
        request.put("stoppedAt", time);
        return request;
    }

    private void invite(long seatId, Map<String, Object> delivery, String email) throws Exception {
        Map<String, Object> guest = new HashMap<>(Map.of("recipient", "평론가", "seatIds", List.of(seatId)));
        if (email != null) {
            guest.put("email", email);
        }
        Map<String, Object> request = new HashMap<>(Map.of("kind", "GROUP", "sessionIds", List.of(saturday), "guests", List.of(guest)));
        request.putAll(delivery);
        junghoon.send("POST", eventPath + "/invitations", request, 201);
    }

    private long liveTickets(long bookingId) {
        Long live = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM ticket WHERE parent_kind = 'BOOKING' AND parent_id = ? AND cancelled_at IS NULL", Long.class, bookingId);
        assertThat(live).isNotNull();
        return live;
    }
}
