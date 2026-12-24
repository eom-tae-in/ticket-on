package com.ticketon.api.checkin;

import com.ticketon.api.booking.BoughtTicketsTestSupport;
import com.ticketon.common.MutableClock;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.test.context.bean.override.convention.TestBean;
import tools.jackson.databind.JsonNode;

/**
 * 공연 당일의 입구 — 극단 새벽의 연극(5/8 · 5/9 19:00 ~ 21:00)에 정문과 옆문이 있다. 시계는 2027-05-08 18:30, 토요일 회차의 검표가 열린 뒤다.
 */
abstract class CheckinTestSupport extends BoughtTicketsTestSupport {

    static final MutableClock CLOCK = MutableClock.at(LocalDateTime.of(2027, 5, 8, 18, 30));

    /** 예매를 받는 날 — 공연 일주일 전. */
    static final LocalDateTime BOOKING_DAY = LocalDateTime.of(2027, 5, 1, 12, 0);
    static final LocalDateTime SATURDAY_DOORS = LocalDateTime.of(2027, 5, 8, 18, 30);

    @TestBean(name = "clock")
    private Clock clock;

    long mainGate;
    long sideGate;

    static Clock clock() {
        return CLOCK;
    }

    /** createPlay 다음에 돈다 — 판매를 시작할 수 있는 날에 멈춰 둔다. */
    @BeforeEach
    void addGates() throws Exception {
        CLOCK.moveTo(BOOKING_DAY);
        mainGate = junghoon.send("POST", eventPath + "/entrances", Map.of("name", "정문"), 201).get("entranceId").asLong();
        sideGate = junghoon.send("POST", eventPath + "/entrances", Map.of("name", "옆문"), 201).get("entranceId").asLong();
    }

    JsonNode issueAccount() throws Exception {
        return junghoon.send("POST", eventPath + "/checkin-account", null, 201);
    }

    /** 그 검표 계정으로 로그인해 입구를 고른 태블릿 하나. */
    Browser tablet(JsonNode account, long entranceId) throws Exception {
        Browser tablet = new Browser();
        logIn(tablet, account, 204);
        tablet.send("PUT", "/api/checkin/entrance", Map.of("entranceId", entranceId), 200);
        return tablet;
    }

    static JsonNode logIn(Browser tablet, JsonNode account, int expectedStatus) throws Exception {
        return tablet.send("POST", "/api/auth/checkin/login",
                Map.of("loginId", account.get("loginId").asString(), "password", account.get("password").asString()), expectedStatus);
    }

    /** 운영진이 [검표 화면 열기]로 이 행사를 열고 입구를 고른다. */
    void openAsStaff(Browser staff, long entranceId) throws Exception {
        staff.send("PUT", "/api/checkin/event", Map.of("organizerId", organizerId(), "eventId", eventId), 200);
        staff.send("PUT", "/api/checkin/entrance", Map.of("entranceId", entranceId), 200);
    }

    static final String SCANS = "/api/checkin/scans";

    static JsonNode scan(Browser tablet, String qr, boolean force) throws Exception {
        return tablet.send("POST", SCANS, Map.of("qrText", qr, "force", force), 200);
    }

    /** 새 관객이 토요일 좌석을 앞에서부터 사고, 그 표들의 QR을 순번대로 돌려준다. */
    List<String> buySaturdaySeats(int count) throws Exception {
        openSales();
        Browser seoyeon = audience();
        return qrsOf(buy(seoyeon, holdSeats(seoyeon, count)));
    }

    List<String> qrsOf(long bookingId) {
        return jdbcTemplate.queryForList("SELECT qr_key FROM ticket WHERE parent_kind = 'BOOKING' AND parent_id = ? ORDER BY sequence", String.class,
                bookingId);
    }

    /** 이 행사의 입장 기록 — 쌓인 순서대로. */
    List<Map<String, Object>> entries() {
        return jdbcTemplate.queryForList("SELECT * FROM entry_record WHERE event_id = ? ORDER BY id", eventId);
    }

    long organizerId() {
        return count("SELECT organizer_id FROM event WHERE id = ?");
    }
}
