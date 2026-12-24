package com.ticketon.api.checkin;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;

/** 검표 계정의 발급 · 로그인 · 입구 · 재발급 · 잠김(#89 완료 조건). Docker가 없는 환경에서는 건너뛴다. */
@DisplayName("검표 계정 (진짜 PostgreSQL · 실제 서버)")
class CheckinAccountIntegrationTest extends CheckinTestSupport {

    private static final String DESK = "/api/checkin/desk";

    @Container
    @ServiceConnection
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    @Test
    @DisplayName("행사마다 하나를 만들고, 비밀번호는 그때만 보이며 해시로만 남는다. 만든 일은 조작 기록에 남는다")
    void issuesOnePerEvent() throws Exception {
        JsonNode before = junghoon.send("GET", eventPath + "/checkin-account", null, 200);
        assertThat(before.hasNonNull("loginId")).isFalse();
        assertThat(before.get("sessionToday").asBoolean()).isFalse();

        JsonNode account = issueAccount();

        assertThat(account.get("loginId").asString()).matches("gate-[0-9]{6}");
        assertThat(account.get("password").asString()).matches("[0-9]{10}");
        assertThat(jdbcTemplate.queryForObject("SELECT password_hash FROM checkin_account WHERE event_id = ?", String.class, eventId))
                .doesNotContain(account.get("password").asString());
        JsonNode after = junghoon.send("GET", eventPath + "/checkin-account", null, 200);
        assertThat(after.get("loginId").asString()).isEqualTo(account.get("loginId").asString());
        assertThat(after.has("password")).isFalse();
        assertThat(junghoon.send("POST", eventPath + "/checkin-account", null, 409).get("code").asString())
                .isEqualTo("CHECKIN_ACCOUNT_ALREADY_ISSUED");
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM staff_operation_record WHERE target_kind = 'CHECKIN_ACCOUNT'",
                Long.class)).isPositive();
    }

    @Test
    @DisplayName("같은 계정으로 로그인한 태블릿 두 대가 저마다 다른 입구를 고르고, 한쪽이 바꿔도 다른 쪽은 그대로다")
    void eachTabletHasItsOwnEntrance() throws Exception {
        JsonNode account = issueAccount();
        CLOCK.moveTo(SATURDAY_DOORS);
        Browser first = tablet(account, mainGate);
        Browser second = tablet(account, sideGate);

        assertThat(selectedEntrance(first)).isEqualTo(mainGate);
        assertThat(selectedEntrance(second)).isEqualTo(sideGate);

        first.send("PUT", "/api/checkin/entrance", Map.of("entranceId", sideGate), 200);
        second.send("PUT", "/api/checkin/entrance", Map.of("entranceId", mainGate), 200);
        assertThat(selectedEntrance(first)).isEqualTo(sideGate);

        JsonNode desk = first.send("GET", DESK, null, 200);
        assertThat(desk.get("eventTitle").asString()).isEqualTo("새벽의 끝");
        assertThat(desk.get("staff").asBoolean()).isFalse();
        assertThat(desk.get("session").get("date").asString()).isEqualTo("2027-05-08");
        assertThat(desk.get("session").get("startTime").asString()).isEqualTo("19:00");
        assertThat(desk.get("session").get("dayNumber").asInt()).isEqualTo(1);
        assertThat(desk.get("session").get("checkinOpensAt").asString()).isEqualTo("2027-05-08T18:00:00+09:00");

        junghoon.send("DELETE", eventPath + "/entrances/" + sideGate, null, 204);
        assertThat(first.send("GET", DESK, null, 200).hasNonNull("selectedEntranceId")).isFalse();
        assertThat(first.send("PUT", "/api/checkin/entrance", Map.of("entranceId", sideGate), 409).get("code").asString())
                .isEqualTo("CHECKIN_ENTRANCE_NOT_CHOSEN");
    }

    @Test
    @DisplayName("공연 당일의 재발급은 경고를 확인해야 하고, 하면 로그인된 태블릿이 전부 끊기며 옛 비밀번호는 쓸 수 없다")
    void reissueDisconnectsEveryTablet() throws Exception {
        JsonNode account = issueAccount();
        CLOCK.moveTo(SATURDAY_DOORS);
        Browser first = tablet(account, mainGate);
        Browser second = tablet(account, sideGate);
        String reissue = eventPath + "/checkin-account/password-reissue";

        JsonNode warning = junghoon.send("POST", reissue, Map.of("disconnectConfirmed", false), 409);
        assertThat(warning.get("code").asString()).isEqualTo("CHECKIN_DISCONNECT_NOT_CONFIRMED");
        assertThat(warning.get("message").asString()).contains("로그인된 태블릿이 전부 끊깁니다");
        first.send("GET", DESK, null, 200);

        JsonNode reissued = junghoon.send("POST", reissue, Map.of("disconnectConfirmed", true), 200);

        assertThat(reissued.get("loginId")).isEqualTo(account.get("loginId"));
        first.send("GET", DESK, null, 401);
        second.send("GET", DESK, null, 401);
        assertThat(logIn(first, account, 409).get("code").asString()).isEqualTo("CHECKIN_LOGIN_FAILED");
        tablet(reissued, mainGate).send("GET", DESK, null, 200);
    }

    @Test
    @DisplayName("비밀번호를 여러 번 틀려 막힌 태블릿도 재발급하면 바로 들어온다")
    void reissueUnblocksTablet() throws Exception {
        JsonNode account = issueAccount();
        Browser tablet = new Browser();
        Map<String, String> wrong = Map.of("loginId", account.get("loginId").asString(), "password", "0000");
        for (int attempt = 0; attempt < 10; attempt++) {
            tablet.send("POST", "/api/auth/checkin/login", wrong, 409);
        }
        assertThat(logIn(tablet, account, 409).get("code").asString()).isEqualTo("LOGIN_TEMPORARILY_BLOCKED");

        logIn(tablet, junghoon.send("POST", eventPath + "/checkin-account/password-reissue", Map.of("disconnectConfirmed", false), 200), 204);
    }

    @Test
    @DisplayName("마지막 회차가 끝나면 로그인이 거부되고, 로그인해 있던 태블릿과 운영진도 막힌다")
    void closesAfterLastSession() throws Exception {
        JsonNode account = issueAccount();
        CLOCK.moveTo(LocalDateTime.of(2027, 5, 9, 20, 59));
        Browser tablet = tablet(account, mainGate);
        openAsStaff(junghoon, mainGate);

        CLOCK.moveTo(LocalDateTime.of(2027, 5, 9, 21, 0));

        assertThat(tablet.send("GET", DESK, null, 409).get("code").asString()).isEqualTo("CHECKIN_CLOSED");
        assertThat(junghoon.send("GET", DESK, null, 409).get("code").asString()).isEqualTo("CHECKIN_CLOSED");
        assertThat(logIn(new Browser(), account, 409).get("code").asString()).isEqualTo("CHECKIN_CLOSED");
    }

    @Test
    @DisplayName("검표 계정에는 주최 영역이 열리지 않고, 다른 행사를 고를 수도 없다")
    void onlyCheckinArea() throws Exception {
        Browser tablet = tablet(issueAccount(), mainGate);

        assertThat(tablet.send("PUT", "/api/checkin/event", Map.of("organizerId", organizerId(), "eventId", eventId), 409).get("code")
                .asString()).isEqualTo("CHECKIN_EVENT_FIXED");
        tablet.send("GET", eventPath + "/checkin-account", null, 401);
    }

    @Test
    @DisplayName("운영진도 같은 화면을 연다. 자기 주최자의 행사만 고를 수 있고, 고르기 전에는 검표할 수 없다")
    void staffOpensTheSameScreen() throws Exception {
        assertThat(junghoon.send("GET", DESK, null, 409).get("code").asString()).isEqualTo("CHECKIN_EVENT_NOT_CHOSEN");
        long otherOrganizer = jdbcTemplate.queryForObject("INSERT INTO organizer (name, status) VALUES ('다른 극단', 'ACTIVE') RETURNING id",
                Long.class);
        junghoon.send("PUT", "/api/checkin/event", Map.of("organizerId", otherOrganizer, "eventId", eventId), 403);

        openAsStaff(junghoon, sideGate);

        JsonNode desk = junghoon.send("GET", DESK, null, 200);
        assertThat(desk.get("staff").asBoolean()).isTrue();
        assertThat(desk.get("selectedEntranceId").asLong()).isEqualTo(sideGate);
    }

    @Test
    @DisplayName("검표 계정으로 로그인했다 로그아웃한 브라우저에서도 운영진 로그인으로 검표 화면이 열린다")
    void leftoverCheckinSessionDoesNotHideStaff() throws Exception {
        JsonNode account = issueAccount();
        logIn(junghoon, account, 204);
        assertThat(junghoon.send("GET", DESK, null, 200).get("staff").asBoolean()).isFalse();
        junghoon.send("POST", "/api/auth/checkin/logout", null, 204);
        junghoon.csrfToken("/api/auth/checkin/login");

        openAsStaff(junghoon, mainGate);

        assertThat(junghoon.send("GET", DESK, null, 200).get("staff").asBoolean()).isTrue();
    }

    private static long selectedEntrance(Browser tablet) throws Exception {
        return tablet.send("GET", DESK, null, 200).get("selectedEntranceId").asLong();
    }
}
