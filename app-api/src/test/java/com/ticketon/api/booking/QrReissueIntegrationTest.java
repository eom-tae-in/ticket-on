package com.ticketon.api.booking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.verify;

import com.ticketon.application.notification.port.out.EmailSendPort;
import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;

/** 관객의 신청부터 관리자의 처리까지 돌린다(#128 완료 조건). Docker가 없는 환경에서는 건너뛴다. */
@DisplayName("QR 재발행 (진짜 PostgreSQL · 실제 서버)")
class QrReissueIntegrationTest extends BoughtTicketsTestSupport {

    @Container
    @ServiceConnection
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    @MockitoSpyBean
    private EmailSendPort emailSendPort;

    @Test
    @DisplayName("신청하고 관리자가 한 장을 재발행하면 그 장의 QR만 바뀌고, 옛 링크는 재발행으로 바뀐 티켓이라고 알리고, 메일 · 문자 · 조작 기록이 남는다")
    void reissued() throws Exception {
        openSales();
        Browser seoyeon = audience();
        long booking = buy(seoyeon, holdSeats(seoyeon, 2));
        List<Long> tickets = ticketsOf(booking);
        List<String> oldKeys = tickets.stream().map(this::qrKeyOf).toList();
        jdbcTemplate.update("UPDATE event_date SET calendar_date = ? WHERE id = (SELECT date_id FROM event_session WHERE id = ?)",
                LocalDate.now().plusDays(2), saturday);

        seoyeon.send("POST", reissuePath(booking), Map.of("ticketIds", tickets, "reason", "LEAKED"), 204);

        assertThat(tickets.stream().map(this::qrKeyOf)).as("신청만으로는 바뀌지 않는다").isEqualTo(oldKeys);
        assertThat(seoyeon.send("GET", reissuePath(booking), null, 200).get("tickets").valueStream().map(ticket -> ticket.get("requested").asBoolean()))
                .containsExactly(true, true);
        Browser admin = admin();
        JsonNode work = workOf(admin);
        assertThat(work.get("title").asString()).startsWith("새벽의 끝 · 예매 ...");
        assertThat(work.get("dueDate").asString()).isEqualTo(LocalDate.now().plusDays(2).toString());
        assertThat(work.get("highlighted").asBoolean()).isTrue();
        String review = "/api/admin/qr-reissue-requests/" + work.get("targetId").asLong();
        JsonNode requested = admin.send("GET", review, null, 200);
        assertThat(requested.get("reason").asString()).isEqualTo("티켓이 외부에 유출됨");
        assertThat(requested.get("tickets").valueStream().map(ticket -> ticket.get("label").asString()))
                .containsExactly("R석 1열 1번", "R석 1열 2번");

        admin.send("POST", review + "/approval", Map.of("ticketIds", List.of(tickets.getFirst())), 204);

        assertThat(qrKeyOf(tickets.get(0))).isNotEqualTo(oldKeys.get(0));
        assertThat(qrKeyOf(tickets.get(1))).isEqualTo(oldKeys.get(1));
        assertThat(share(oldKeys.get(0)).get("invalid").get("reason").asString()).isEqualTo("REISSUED");
        assertThat(share(oldKeys.get(0)).get("invalid").get("title").asString()).isEqualTo("재발행으로 바뀐 티켓입니다");
        assertThat(share(qrKeyOf(tickets.get(0))).get("invalid").isNull()).isTrue();
        assertThat(count("SELECT count(*) FROM ticket_previous_qr_key JOIN ticket ON ticket.id = ticket_id WHERE event_id = ?")).isEqualTo(1);
        assertThat(workOf(admin)).isNull();
        JsonNode reviewed = admin.send("GET", review, null, 200);
        assertThat(reviewed.get("status").asString()).isEqualTo("REISSUED");
        assertThat(reviewed.get("tickets").valueStream().map(ticket -> ticket.get("reissued").asBoolean())).containsExactly(true, false);
        assertThat(jdbcTemplate.queryForList("SELECT channel FROM notification_send_record WHERE kind = 'QR_REISSUED'", String.class))
                .containsExactlyInAnyOrder("EMAIL", "SMS");
        verify(emailSendPort, atLeast(1)).send(argThat(mail -> mail != null && mail.body().contains("저장해 둔 QR 캡처도 새로 저장하세요")));
        assertThat(jdbcTemplate.queryForObject("SELECT summary FROM admin_operation_record WHERE operation_kind = 'REISSUE_TICKET_QR' AND target_id = ?",
                String.class, work.get("targetId").asLong())).startsWith("QR 재발행 — 새벽의 끝 · 예매 ...").endsWith("1장");
        assertThat(admin.send("POST", review + "/rejection", Map.of("reason", "늦음"), 409).get("code").asString())
                .isEqualTo("QR_REISSUE_ALREADY_REVIEWED");
    }

    @Test
    @DisplayName("반려하면 QR은 그대로이고 사유를 메일로 알린다. 다시 신청할 수 있다")
    void rejected() throws Exception {
        openSales();
        Browser seoyeon = audience();
        long booking = buy(seoyeon, holdSeats(seoyeon, 1));
        List<Long> tickets = ticketsOf(booking);
        String key = qrKeyOf(tickets.getFirst());
        Map<String, Object> other = Map.of("ticketIds", tickets, "reason", "OTHER", "reasonText", "화면을 찍힌 것 같아요");
        seoyeon.send("POST", reissuePath(booking), other, 204);
        Browser admin = admin();
        String review = "/api/admin/qr-reissue-requests/" + workOf(admin).get("targetId").asLong();
        assertThat(admin.send("GET", review, null, 200).get("reason").asString()).isEqualTo("화면을 찍힌 것 같아요");

        admin.send("POST", review + "/rejection", Map.of("reason", "유출된 정황을 확인할 수 없습니다."), 204);

        assertThat(qrKeyOf(tickets.getFirst())).isEqualTo(key);
        verify(emailSendPort, atLeast(1)).send(argThat(mail -> mail != null && mail.body().contains("사유: 유출된 정황을 확인할 수 없습니다.")));
        assertThat(admin.send("GET", review, null, 200).get("rejectionReason").asString()).isEqualTo("유출된 정황을 확인할 수 없습니다.");
        seoyeon.send("POST", reissuePath(booking), other, 204);
    }

    @Test
    @DisplayName("이미 신청했거나 취소됐거나 남의 티켓이면 거절하고, 관객은 직접 재발행하지 못한다")
    void refused() throws Exception {
        openSales();
        Browser seoyeon = audience();
        long booking = buy(seoyeon, holdSeats(seoyeon, 2));
        List<Long> tickets = ticketsOf(booking);
        Map<String, Object> first = Map.of("ticketIds", List.of(tickets.get(0)), "reason", "ACCOUNT_STOLEN");

        List<HttpResponse<String>> answers = atOnce(() -> seoyeon.exchange("POST", reissuePath(booking), first),
                () -> seoyeon.exchange("POST", reissuePath(booking), first));

        assertThat(answers).extracting(HttpResponse::statusCode).containsExactlyInAnyOrder(204, 409);
        assertThat(seoyeon.send("POST", reissuePath(booking), first, 409).get("code").asString()).isEqualTo("QR_REISSUE_ALREADY_REQUESTED");
        jdbcTemplate.update("UPDATE ticket SET cancelled_at = now(), cancellation_reason = 'AUDIENCE_CANCELLATION' WHERE id = ?", tickets.get(1));
        assertThat(seoyeon.send("POST", reissuePath(booking), Map.of("ticketIds", List.of(tickets.get(1)), "reason", "LEAKED"), 409).get("code")
                .asString()).isEqualTo("TICKET_QR_CANCELLED");
        assertThat(seoyeon.send("GET", reissuePath(booking), null, 200).get("tickets")).hasSize(1);
        Browser friend = audience();
        assertThat(friend.send("POST", reissuePath(booking), first, 404).get("code").asString()).isEqualTo("BOOKING_NOT_FOUND");
        seoyeon.send("POST", reissuePath(booking), Map.of("ticketIds", List.of(tickets.get(0)), "reason", "OTHER"), 400);
        long request = count("SELECT id FROM qr_reissue_request WHERE event_id = ?");
        seoyeon.send("POST", "/api/admin/qr-reissue-requests/" + request + "/approval", Map.of("ticketIds", List.of(tickets.get(0))), 401);
    }

    private Browser admin() throws Exception {
        String email = "admin-" + UUID.randomUUID().toString().substring(0, 8) + "@ticket-on.example";
        jdbcTemplate.update("INSERT INTO admin_account (grade, email, email_lowercase, password_hash, issued_at) VALUES ('ADMIN', ?, ?, ?, now())",
                email, email, passwordHash());
        Browser browser = new Browser();
        browser.send("POST", "/api/auth/admin/login", Map.of("email", email, "password", "saebyeok1234!"), 200);
        return browser;
    }

    /** 이 행사의 재발행 신청. 없으면 null. */
    private JsonNode workOf(Browser admin) throws Exception {
        List<Long> ofEvent = jdbcTemplate.queryForList("SELECT id FROM qr_reissue_request WHERE event_id = ?", Long.class, eventId);
        return admin.send("GET", "/api/admin/work-queue", null, 200).get("items").valueStream()
                .filter(item -> item.get("kind").asString().equals("QR_REISSUE") && ofEvent.contains(item.get("targetId").asLong()))
                .findFirst().orElse(null);
    }

    private JsonNode share(String qrKey) throws Exception {
        return new Browser().send("GET", "/api/public/shared-tickets/" + qrKey, null, 200);
    }

    private List<Long> ticketsOf(long bookingId) {
        return jdbcTemplate.queryForList("SELECT id FROM ticket WHERE parent_kind = 'BOOKING' AND parent_id = ? ORDER BY sequence", Long.class,
                bookingId);
    }

    private String qrKeyOf(long ticketId) {
        return jdbcTemplate.queryForObject("SELECT qr_key FROM ticket WHERE id = ?", String.class, ticketId);
    }

    private static String reissuePath(long bookingId) {
        return "/api/audience/bookings/" + bookingId + "/qr-reissue";
    }
}
