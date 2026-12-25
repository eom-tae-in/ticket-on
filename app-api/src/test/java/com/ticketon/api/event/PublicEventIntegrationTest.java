package com.ticketon.api.event;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;

/** 행사 상세를 실제 HTTP로 본다 — 담긴 내용, 상태마다의 차이, 링크 전용 · 암호 · 미리보기 · 삭제(#62 완료 조건). */
@DisplayName("행사 상세 (진짜 PostgreSQL · 실제 서버)")
class PublicEventIntegrationTest extends PublicEventTestSupport {

    @Container
    @ServiceConnection
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    private static final String EVENT_PASSWORD = "dawn2026";

    private Browser visitor;
    private LocalDate saturday;
    private LocalDate sunday;
    private TestEvent play;

    @BeforeEach
    void createPlay() throws Exception {
        visitor = new Browser();
        saturday = today.plusDays(10);
        sunday = today.plusDays(11);
        play = createPlay("새벽의 끝 " + suffix, 20, saturday, sunday);
    }

    @Test
    @DisplayName("판매 중인 행사 — 회차마다 잔여와 출연, 구역마다 회차 조정을 반영한 가격이 나온다")
    void onSale() throws Exception {
        long sundaySession = sessionOn(play, sunday);
        junghoon.send("PUT", play.path() + "/schedule/sessions/" + sundaySession + "/performers", Map.of("performers", "김배우 · 박배우"), 200);
        junghoon.send("PUT", play.path() + "/schedule/sessions/" + sundaySession + "/price-adjustment", Map.of("kind", "AMOUNT", "amount", 5_000),
                200);
        startSales(play);
        jdbcTemplate.update("UPDATE quantity_zone_stock SET sold_count = 3, staff_reserved_count = 2, invited_count = 4 WHERE session_id = ?",
                sessionOn(play, saturday));
        jdbcTemplate.update("UPDATE seat_stock SET status = 'EXCLUDED' WHERE session_id = ? AND seat_id = (SELECT min(seat_id) FROM seat_stock "
                + "WHERE session_id = ?)", sessionOn(play, saturday), sessionOn(play, saturday));

        JsonNode detail = visitor.get(path(play));

        assertThat(detail.get("status").asString()).isEqualTo("ON_SALE");
        assertThat(detail.get("preview").asBoolean()).isFalse();
        assertThat(detail.get("title").asString()).isEqualTo("새벽의 끝 " + suffix);
        assertThat(detail.get("categoryName").asString()).isEqualTo("연극");
        assertThat(detail.get("organizerName").asString()).isEqualTo(organizerName);
        assertThat(detail.get("maxSeatsPerSelection").asInt()).isEqualTo(4);
        assertThat(detail.get("serverTime").asString()).endsWith("+09:00");
        assertThat(detail.get("sessions")).hasSize(2);
        JsonNode first = detail.get("sessions").get(0);
        assertThat(first.get("date").asString()).isEqualTo(saturday.toString());
        assertThat(first.get("startTime").asString()).isEqualTo("19:00");
        assertThat(first.get("status").asString()).isEqualTo("ON_SALE");
        assertThat(first.get("performers").isNull()).isTrue();
        // R석 8석 가운데 하나는 판매 제외, 스탠딩 20명 가운데 3장 팔리고 관계자 몫은 확보 2와 초대 4 중 큰 쪽
        assertThat(first.get("remaining").asInt()).isEqualTo(7 + 13);
        assertThat(first.get("badge").isNull()).isTrue();
        assertThat(first.get("zones")).extracting(zone -> zone.get("remaining").asInt()).containsExactly(7, 13);
        JsonNode second = detail.get("sessions").get(1);
        assertThat(second.get("performers").asString()).isEqualTo("김배우 · 박배우");
        assertThat(second.get("zones")).extracting(zone -> zone.get("regularPrice").asLong()).containsExactly(55_000L, 35_000L);
        JsonNode reserved = detail.get("zones").get(0);
        assertThat(reserved.get("name").asString()).isEqualTo("R석");
        assertThat(reserved.get("lowestPrice").asLong()).isEqualTo(50_000);
        assertThat(reserved.get("highestPrice").asLong()).isEqualTo(55_000);
        assertThat(reserved.get("earlyBirdPrice").isNull()).isTrue();
        assertThat(detail.get("cancellationFeeTiers")).extracting(tier -> tier.get("fromDaysBefore").asInt()).contains(0);
    }

    @Test
    @DisplayName("거의 찬 회차에만 매진 임박, 다 찬 회차에는 매진이 붙는다")
    void sessionBadges() throws Exception {
        startSales(play);
        leaveOnly(play, saturday, 2);
        leaveOnly(play, sunday, 0);

        JsonNode sessions = visitor.get(path(play)).get("sessions");

        assertThat(sessions).extracting(session -> session.get("badge").asString()).containsExactly("ALMOST_SOLD_OUT", "SOLD_OUT");
        assertThat(sessions).extracting(session -> session.get("remaining").asInt()).containsExactly(2, 0);
    }

    @Test
    @DisplayName("조기예매는 가격과 임박 단계만 보이고 남은 몫의 숫자는 없다")
    void earlyBirdWithoutNumbers() throws Exception {
        junghoon.send("POST", play.path() + "/early-birds", Map.of("discount", Map.of("method", "RATE", "value", 30), "period",
                Map.of("startsAt", today.minusDays(1) + "T00:00:00+09:00", "endsAt", today.plusDays(9) + "T00:00:00+09:00"), "quantity", 10,
                "singleSessionExcluded", false, "excludedZoneIds", List.of(), "excludedBundleProductIds", List.of()), 201);
        startSales(play);
        jdbcTemplate.update("UPDATE early_bird SET claimed_count = 9 WHERE event_id = ?", play.id());

        JsonNode detail = visitor.get(path(play));

        JsonNode reserved = detail.get("zones").get(0);
        assertThat(reserved.get("earlyBirdPrice").asLong()).isEqualTo(35_000);
        assertThat(reserved.get("earlyBirdUrgency").asString()).isEqualTo("ALMOST_GONE");
        assertThat(detail.get("sessions").get(0).get("zones").get(0).get("currentPrice").asLong()).isEqualTo(35_000);
        assertThat(detail.toString()).doesNotContain("claimed", "quantity");
    }

    @Test
    @DisplayName("묶음권의 시작 가격은 지금 살 수 있는 회차로만 계산하고, 살 수 없으면 비운다")
    void bundleStartingPrice() throws Exception {
        List<Long> dates = jdbcTemplate.queryForList("SELECT id FROM event_date WHERE event_id = ? ORDER BY id", Long.class, play.id());
        long standing = queryLong("SELECT id FROM event_zone WHERE event_id = ? AND kind = 'QUANTITY'", play.id());
        junghoon.send("POST", play.path() + "/bundle-products", Map.of("name", "2일권", "dateIds", dates, "zoneIds", List.of(standing),
                "discountRate", 10), 201);
        startSales(play);

        JsonNode bundle = visitor.get(path(play)).get("bundles").get(0);
        assertThat(bundle.get("name").asString()).isEqualTo("2일권");
        assertThat(bundle.get("dates")).hasSize(2);
        assertThat(bundle.get("startingPrice").asLong()).isEqualTo(54_000);

        leaveOnly(play, sunday, 0);
        assertThat(visitor.get(path(play)).get("bundles").get(0).get("startingPrice").isNull()).isTrue();
    }

    @Test
    @DisplayName("오픈 전에는 서버 시각과 오픈 시각, 가격이 나오고 잔여는 나오지 않는다")
    void beforeOpen() throws Exception {
        jdbcTemplate.update("UPDATE event SET booking_opens_at = now() + interval '1 day' WHERE id = ?", play.id());
        startSales(play);

        JsonNode detail = visitor.get(path(play));

        assertThat(detail.get("status").asString()).isEqualTo("AWAITING_OPEN");
        assertThat(detail.get("bookingOpensAt").asString()).endsWith("+09:00");
        assertThat(detail.get("sessions").get(0).get("remaining").isNull()).isTrue();
        assertThat(detail.get("sessions").get(0).get("zones").get(0).get("remaining").isNull()).isTrue();
        assertThat(detail.get("zones")).hasSize(2);
    }

    @Test
    @DisplayName("판매를 중단하면 주최자가 적은 사유가 나온다")
    void pausedWithReason() throws Exception {
        startSales(play);
        junghoon.send("POST", play.path() + "/sales/pause", Map.of("reason", "무대 점검이 길어지고 있습니다"), 200);

        JsonNode detail = visitor.get(path(play));

        assertThat(detail.get("status").asString()).isEqualTo("SALES_PAUSED");
        assertThat(detail.get("pauseReason").asString()).isEqualTo("무대 점검이 길어지고 있습니다");
    }

    @Test
    @DisplayName("끝났거나 취소된 행사는 소개와 회차만 남고 가격 · 잔여 · 묶음권이 없다")
    void finishedEventHasNothingToChoose() throws Exception {
        startSales(play);
        for (String status : List.of("ENDED", "CANCELLED")) {
            jdbcTemplate.update("UPDATE event SET status = ?, ended_at = CASE WHEN ? = 'ENDED' THEN now() END WHERE id = ?", status, status,
                    play.id());

            JsonNode detail = visitor.get(path(play));

            assertThat(detail.get("status").asString()).isEqualTo(status);
            assertThat(detail.get("introduction").asString()).isNotEmpty();
            assertThat(detail.get("posterUrl").asString()).isNotEmpty();
            assertThat(detail.get("endedOn").asString()).isEqualTo(sunday.toString());
            assertThat(detail.get("zones")).isEmpty();
            assertThat(detail.get("bundles")).isEmpty();
            assertThat(detail.get("sessions")).allSatisfy(session -> {
                assertThat(session.get("remaining").isNull()).isTrue();
                assertThat(session.get("zones")).isEmpty();
            });
        }
    }

    @Test
    @DisplayName("취소된 회차는 취소로 나오고 가격 범위에서 빠진다")
    void cancelledSession() throws Exception {
        junghoon.send("PUT", play.path() + "/schedule/sessions/" + sessionOn(play, sunday) + "/price-adjustment",
                Map.of("kind", "AMOUNT", "amount", 5_000), 200);
        startSales(play);
        jdbcTemplate.update("UPDATE event_session SET cancelled_at = now() WHERE id = ?", sessionOn(play, sunday));

        JsonNode detail = visitor.get(path(play));

        assertThat(detail.get("sessions").get(1).get("status").asString()).isEqualTo("CANCELLED");
        assertThat(detail.get("sessions").get(1).get("zones")).isEmpty();
        assertThat(detail.get("zones").get(0).get("highestPrice").asLong()).isEqualTo(50_000);
    }

    @Test
    @DisplayName("사업자 주최자는 상호 · 대표자 · 주소 · 전화 · 사업자등록번호가, 비사업자는 주최자명만 나온다")
    void seller() throws Exception {
        startSales(play);
        assertThat(visitor.get(path(play)).get("business").isNull()).isTrue();

        jdbcTemplate.update("""
                UPDATE organizer SET business_status = 'BUSINESS', business_trade_name = '새벽컴퍼니', business_representative_name = '박정훈',
                    business_address = '서울특별시 종로구 대학로 1', business_phone_number = '02-1234-5678', business_registration_number = '1234567891',
                    settlement_bank_name = '새벽은행', settlement_account_number = '110123456789', settlement_account_holder = '박정훈'
                WHERE id = ?""", organizerId);

        JsonNode detail = visitor.get(path(play));
        JsonNode business = detail.get("business");
        assertThat(business.get("tradeName").asString()).isEqualTo("새벽컴퍼니");
        assertThat(business.get("representativeName").asString()).isEqualTo("박정훈");
        assertThat(business.get("address").asString()).isEqualTo("서울특별시 종로구 대학로 1");
        assertThat(business.get("phoneNumber").asString()).isEqualTo("02-1234-5678");
        assertThat(business.get("registrationNumber").asString()).isEqualTo("123-45-67891");
        assertThat(detail.toString()).doesNotContain("110123456789", "새벽은행");
    }

    @Test
    @DisplayName("링크 전용 행사는 주소를 알면 열리고, 작성 중 · 없는 주소는 없는 행사, 지운 행사는 삭제된 행사라고 알린다")
    void access() throws Exception {
        assertThat(visitor.send("GET", path(play), null, 404).get("code").asString()).isEqualTo("EVENT_NOT_FOUND");
        startSales(play);
        changeVisibility(play, "LINK_ONLY");
        assertThat(visitor.get(path(play)).get("status").asString()).isEqualTo("ON_SALE");
        assertThat(visitor.send("GET", "/api/public/events/" + "x".repeat(32), null, 404).get("code").asString()).isEqualTo("EVENT_NOT_FOUND");
        assertThat(visitor.send("GET", "/api/public/events/1", null, 404).get("code").asString()).isEqualTo("EVENT_NOT_FOUND");

        jdbcTemplate.update("UPDATE event SET deleted_at = now() WHERE id = ?", play.id());
        JsonNode deleted = visitor.send("GET", path(play), null, 404);
        assertThat(deleted.get("code").asString()).isEqualTo("EVENT_DELETED");
        assertThat(deleted.get("message").asString()).isEqualTo("삭제된 행사입니다");
    }

    @Test
    @DisplayName("암호 보호 — 틀리면 막히고, 맞으면 열리고, 다른 브라우저에는 이어지지 않고, 주최자가 암호를 바꾸면 다시 묻는다")
    void passwordProtected() throws Exception {
        protectWithPassword(EVENT_PASSWORD);
        startSales(play);
        assertThat(visitor.send("GET", path(play), null, 403).get("code").asString()).isEqualTo("EVENT_PASSWORD_NEEDED");
        assertThat(visitor.send("POST", path(play) + "/unlock", Map.of("password", "wrong"), 409).get("code").asString())
                .isEqualTo("EVENT_PASSWORD_MISMATCH");
        visitor.send("GET", path(play), null, 403);

        visitor.send("POST", path(play) + "/unlock", Map.of("password", EVENT_PASSWORD), 204);

        assertThat(visitor.get(path(play)).get("title").asString()).isEqualTo("새벽의 끝 " + suffix);
        new Browser().send("GET", path(play), null, 403);

        protectWithPassword("changed");
        visitor.send("GET", path(play), null, 403);
    }

    @Test
    @DisplayName("행사 암호를 10번 연속 틀리면 그 접속 주소에서는 맞는 암호로도 열리지 않는다. 중간에 맞히면 처음부터 다시 센다")
    void blocksGuessingEventPassword() throws Exception {
        protectWithPassword(EVENT_PASSWORD);
        startSales(play);
        String unlock = path(play) + "/unlock";
        visitor.send("POST", unlock, Map.of("password", "wrong"), 409);
        visitor.send("POST", unlock, Map.of("password", EVENT_PASSWORD), 204);
        for (int attempt = 1; attempt <= 10; attempt++) {
            assertThat(visitor.send("POST", unlock, Map.of("password", "wrong"), 409).get("code").asString())
                    .isEqualTo("EVENT_PASSWORD_MISMATCH");
        }

        JsonNode blocked = visitor.send("POST", unlock, Map.of("password", EVENT_PASSWORD), 409);

        assertThat(blocked.get("code").asString()).isEqualTo("EVENT_PASSWORD_TEMPORARILY_BLOCKED");
        assertThat(blocked.get("message").asString()).isEqualTo("암호를 10번 연속 틀려 15분 동안 열 수 없습니다. 잠시 후 다시 시도해 주세요.");
    }

    @Test
    @DisplayName("암호 보호 행사는 암호를 맞힌 관객만 좌석을 고를 수 있다")
    void passwordGuardsBooking() throws Exception {
        protectWithPassword(EVENT_PASSWORD);
        startSales(play);
        Browser seoyeon = audience();
        String holds = "/api/audience/events/" + play.publicAddress() + "/seat-holds";
        Map<String, Object> choice = Map.of("sessionIds", List.of(sessionOn(play, saturday)));
        assertThat(seoyeon.send("POST", holds, choice, 403).get("code").asString()).isEqualTo("EVENT_PASSWORD_NEEDED");

        seoyeon.send("POST", path(play) + "/unlock", Map.of("password", EVENT_PASSWORD), 204);

        seoyeon.send("POST", holds, choice, 200);
    }

    @Test
    @DisplayName("미리보기 링크로는 작성 중이거나 암호가 걸린 행사도 열리고, 예매할 수 없다고 알린다. 다른 행사의 열쇠로는 열리지 않는다")
    void previewLink() throws Exception {
        String token = previewToken(play);
        TestEvent other = createEvent("다른 행사 " + suffix, "PERFORMANCE", "연극");

        JsonNode detail = visitor.get(path(play) + "?preview=" + token);

        assertThat(detail.get("preview").asBoolean()).isTrue();
        assertThat(detail.get("status").asString()).isEqualTo("DRAFT");
        assertThat(detail.get("zones")).hasSize(2);
        assertThat(visitor.get(path(other) + "?preview=" + previewToken(other)).get("sessionMode").isNull()).isTrue();
        visitor.send("GET", path(other) + "?preview=" + token, null, 404);
        visitor.send("GET", path(play) + "?preview=wrong", null, 404);

        protectWithPassword(EVENT_PASSWORD);
        startSales(play);
        assertThat(visitor.get(path(play) + "?preview=" + token).get("preview").asBoolean()).isTrue();
    }

    private String previewToken(TestEvent event) throws Exception {
        return junghoon.send("POST", event.path() + "/preview-link", null, 200).get("previewToken").asString();
    }

    private void protectWithPassword(String password) throws Exception {
        Map<String, Object> settings = Map.of("visibility", "PASSWORD_PROTECTED", "newPassword", password, "bookingCloseLeadMinutes", 60,
                "checkinOpenLeadMinutes", 60, "maxSeatsPerSelection", 4, "sessionChoice", "NONE", "reentryAllowed", false,
                "cancellationFeeTiers", List.of(tier(10, 0), tier(7, 10), tier(3, 20), tier(1, 30), tier(0, 90)));
        junghoon.send("PUT", play.path() + "/booking-settings", settings, 200);
    }

    private static Map<String, Object> tier(int fromDaysBefore, int deductionRatePercent) {
        return Map.of("fromDaysBefore", fromDaysBefore, "deductionRatePercent", deductionRatePercent);
    }

    private static String path(TestEvent event) {
        return "/api/public/events/" + event.publicAddress();
    }
}
