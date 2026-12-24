package com.ticketon.api.booking;

import static org.assertj.core.api.Assertions.assertThat;

import com.ticketon.application.event.port.in.AdvanceEventStatusesUseCase;
import com.ticketon.application.event.port.in.SendDueOpenAlertsUseCase;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;

/** 예매 오픈 알림의 신청부터 발송까지(#60 완료 조건). 오픈 시각은 표의 값을 옮겨 맞춘다. */
@DisplayName("예매 오픈 알림 (진짜 PostgreSQL · 실제 서버)")
class OpenAlertIntegrationTest extends BoughtTicketsTestSupport {

    private static final String LIST = "/api/audience/open-alerts";

    @Container
    @ServiceConnection
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    @Autowired
    private AdvanceEventStatusesUseCase advanceEventStatusesUseCase;
    @Autowired
    private SendDueOpenAlertsUseCase sendDueOpenAlertsUseCase;

    @Test
    @DisplayName("신청하면 목록과 주최자의 신청 수에 보이고, 열리면 메일과 문자가 한 번 간 뒤 목록에서 빠진다. 해제한 사람에게는 가지 않는다")
    void requestToSend() throws Exception {
        awaitOpening();
        Browser seoyeon = audience();
        Browser friend = audience();
        assertThat(seoyeon.send("GET", alertPath(), null, 200).get("requested").asBoolean()).isFalse();

        seoyeon.send("PUT", alertPath(), null, 200);
        assertThat(seoyeon.send("PUT", alertPath(), null, 200).get("requested").asBoolean()).isTrue();
        friend.send("PUT", alertPath(), null, 200);
        assertThat(junghoon.send("GET", eventPath + "/booking-status", null, 200).get("openAlertRequestCount").asInt()).isEqualTo(2);
        friend.send("DELETE", alertPath(), null, 204);

        assertThat(titlesOf(seoyeon)).containsExactly("새벽의 끝");
        assertThat(titlesOf(friend)).isEmpty();
        assertThat(sendDueOpenAlertsUseCase.sendDue()).isZero();

        jdbcTemplate.update("UPDATE event SET booking_opens_at = now() - interval '1 second' WHERE id = ?", eventId);
        advanceEventStatusesUseCase.advance();
        jdbcTemplate.update("INSERT INTO event_page_takedown (event_id, reason, taken_down_at) VALUES (?, '확인', now())", eventId);
        assertThat(sendDueOpenAlertsUseCase.sendDue()).as("페이지가 내려가 있는 동안은 기다린다").isZero();
        jdbcTemplate.update("UPDATE event_page_takedown SET restored_at = now() WHERE event_id = ?", eventId);
        assertThat(sendDueOpenAlertsUseCase.sendDue()).isEqualTo(1);
        assertThat(sendDueOpenAlertsUseCase.sendDue()).isZero();

        assertThat(channelsOf(seoyeon, "BOOKING_OPENED")).containsExactlyInAnyOrder("EMAIL", "SMS");
        assertThat(titlesOf(seoyeon)).isEmpty();
        assertThat(friend.send("PUT", alertPath(), null, 409).get("code").asString()).isEqualTo("OPEN_ALERT_NOT_AVAILABLE");
        assertThat(junghoon.send("GET", eventPath + "/booking-status", null, 200).get("openAlertRequestCount").isNull()).isTrue();
    }

    @Test
    @DisplayName("예매 오픈 알림을 꺼 둔 사람에게는 꺼져 있다고 알려 주고 보내지 않는다. 행사가 삭제되면 설정과 상관없이 메일로 알린다")
    void turnedOffAndDeleted() throws Exception {
        awaitOpening();
        Browser seoyeon = audience();
        jdbcTemplate.update("""
                INSERT INTO audience_notification_preference (audience_account_id, preference, receives) VALUES (?, 'BOOKING_OPEN', false)""",
                idOf(seoyeon));

        assertThat(seoyeon.send("PUT", alertPath(), null, 200).get("receiving").asBoolean()).isFalse();
        junghoon.send("DELETE", eventPath, null, 204);

        assertThat(titlesOf(seoyeon)).isEmpty();
        assertThat(sendDueOpenAlertsUseCase.sendDue()).isEqualTo(1);
        assertThat(channelsOf(seoyeon, "EVENT_DELETED")).containsExactly("EMAIL");
    }

    @Test
    @DisplayName("로그인하지 않으면 401, 암호 보호 행사는 암호를 맞힌 뒤에만 신청한다")
    void whoRequests() throws Exception {
        awaitOpening();
        new Browser().send("PUT", alertPath(), null, 401);
        jdbcTemplate.update("UPDATE event SET visibility = 'PASSWORD_PROTECTED', password_hash = ? WHERE id = ?", passwordHash(), eventId);
        Browser seoyeon = audience();

        assertThat(seoyeon.send("PUT", alertPath(), null, 403).get("code").asString()).isEqualTo("EVENT_PASSWORD_NEEDED");
        seoyeon.send("POST", "/api/public/events/" + publicAddress + "/unlock", Map.of("password", PASSWORD), 204);
        seoyeon.send("PUT", alertPath(), null, 200);
    }

    private void awaitOpening() {
        jdbcTemplate.update("""
                UPDATE event SET status = 'AWAITING_OPEN', booking_opens_at = now() + interval '7 days' WHERE id = ?""", eventId);
    }

    private String alertPath() {
        return "/api/audience/events/" + publicAddress + "/open-alert";
    }

    private static List<String> titlesOf(Browser audience) throws Exception {
        return audience.send("GET", LIST, null, 200).get("events").valueStream().map(event -> event.get("title").asString()).toList();
    }

    private List<String> channelsOf(Browser audience, String kind) throws Exception {
        return jdbcTemplate.queryForList("""
                SELECT record.channel FROM notification_send_record record
                JOIN audience_account account ON record.recipient_address IN (account.email, account.phone_number)
                WHERE account.id = ? AND record.kind = ?""", String.class, idOf(audience), kind);
    }

    private long idOf(Browser audience) throws Exception {
        JsonNode account = audience.send("GET", "/api/audience/account", null, 200);
        Long id = jdbcTemplate.queryForObject("SELECT id FROM audience_account WHERE email = ?", Long.class, account.get("email").asString());
        assertThat(id).isNotNull();
        return id;
    }
}
