package com.ticketon.api.event;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;

/** 공개 행사 목록을 실제 HTTP로 본다 — 무엇이 나오고, 어떤 차례이고, 어떤 배지가 붙는지(#61 완료 조건). */
@DisplayName("공개 행사 목록 (진짜 PostgreSQL · 실제 서버)")
class PublicEventListIntegrationTest extends PublicEventTestSupport {

    @Container
    @ServiceConnection
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    private Browser visitor;

    @BeforeEach
    void openBrowser() {
        visitor = new Browser();
    }

    @Test
    @DisplayName("로그인하지 않아도 카드에 포스터 · 제목 · 유형 · 기간 · 장소 · 주최자명이 보이고, 잔여 숫자는 어디에도 없다")
    void card() throws Exception {
        TestEvent play = createPlay("새벽의 끝 " + suffix, 100, today.plusDays(10), today.plusDays(12));
        startSales(play);

        JsonNode page = visitor.get(list(""));

        assertThat(page.get("totalCount").asInt()).isEqualTo(1);
        assertThat(page.get("hasNext").asBoolean()).isFalse();
        JsonNode card = page.get("events").get(0);
        assertThat(card.propertyNames()).containsExactlyInAnyOrder("publicAddress", "title", "type", "posterUrl", "firstDate", "lastDate",
                "venueName", "organizerName", "badge");
        assertThat(card.get("publicAddress").asString()).isEqualTo(play.publicAddress());
        assertThat(card.get("title").asString()).isEqualTo("새벽의 끝 " + suffix);
        assertThat(card.get("type").asString()).isEqualTo("PERFORMANCE");
        assertThat(card.get("posterUrl").asString()).contains("/event-posters/");
        assertThat(card.get("firstDate").asString()).isEqualTo(today.plusDays(10).toString());
        assertThat(card.get("lastDate").asString()).isEqualTo(today.plusDays(12).toString());
        assertThat(card.get("venueName").asString()).isEqualTo("새벽 소극장");
        assertThat(card.get("organizerName").asString()).isEqualTo(organizerName);
        assertThat(card.get("badge").isNull()).isTrue();
    }

    @Test
    @DisplayName("링크 전용 · 암호 보호 · 작성 중 · 삭제 · 판매 종료 · 취소된 행사는 나오지 않고, 오픈 전 행사는 나온다")
    void onlyListedEvents() throws Exception {
        TestEvent awaiting = createPlay("오픈 전 " + suffix, 100, today.plusDays(10));
        jdbcTemplate.update("UPDATE event SET booking_opens_at = now() + interval '1 day' WHERE id = ?", awaiting.id());
        startSales(awaiting);
        createPlay("작성 중 " + suffix, 100, today.plusDays(10));
        TestEvent linkOnly = onSale("링크 전용");
        changeVisibility(linkOnly, "LINK_ONLY");
        TestEvent password = onSale("암호 보호");
        jdbcTemplate.update("UPDATE event SET visibility = 'PASSWORD_PROTECTED', password_hash = 'x' WHERE id = ?", password.id());
        for (String status : List.of("SALES_CLOSED", "ENDED", "SETTLED", "CANCELLED")) {
            TestEvent over = onSale(status);
            jdbcTemplate.update("UPDATE event SET status = ? WHERE id = ?", status, over.id());
        }
        TestEvent deleted = onSale("삭제");
        jdbcTemplate.update("UPDATE event SET deleted_at = now() WHERE id = ?", deleted.id());

        assertThat(titles(list(""))).containsExactly("오픈 전 " + suffix);
    }

    @Test
    @DisplayName("상태를 옮기는 작업이 돌기 전이라도 마지막 회차의 예매가 끝났으면 나오지 않는다")
    void bookingClosedByTime() throws Exception {
        TestEvent play = onSale("오늘 끝난 공연");
        jdbcTemplate.update("UPDATE event_date SET calendar_date = ? WHERE event_id = ?", today.minusDays(1), play.id());

        assertThat(titles(list(""))).isEmpty();
    }

    @Test
    @DisplayName("판매를 중단한 행사는 숨기지 않고 '판매 일시 중단'으로 보인다 — 매진 임박이어도 중단을 먼저 알린다")
    void pausedStaysListed() throws Exception {
        TestEvent play = onSale("중단한 공연");
        leaveOnly(play, today.plusDays(10), 1);
        junghoon.send("POST", play.path() + "/sales/pause", Map.of(), 200);

        assertThat(badge(play)).isEqualTo("SALES_PAUSED");
    }

    @Test
    @DisplayName("한 회차라도 거의 찼으면 매진 임박, 모두 찼으면 매진, 매진과 여유만 섞이면 배지가 없다")
    void remainingBadges() throws Exception {
        LocalDate first = today.plusDays(10);
        LocalDate second = today.plusDays(11);
        TestEvent play = createPlay("배지 " + suffix, 100, first, second);
        startSales(play);
        assertThat(badge(play)).isNull();

        leaveOnly(play, first, 9);
        assertThat(badge(play)).isEqualTo("ALMOST_SOLD_OUT");

        leaveOnly(play, first, 0);
        assertThat(badge(play)).isNull();

        leaveOnly(play, second, 0);
        assertThat(badge(play)).isEqualTo("SOLD_OUT");
    }

    @Test
    @DisplayName("작은 행사는 아직 안 팔렸으면 10석 이하라도 임박이 아니고, 관계자석은 절반을 셀 때 뺀다")
    void smallEventIsNotImminentFromStart() throws Exception {
        TestEvent play = createEvent("작은 공연 " + suffix, "PERFORMANCE", "연극");
        junghoon.send("PUT", play.path() + "/schedule/session-mode", Map.of("sessionMode", "TIMED"), 200);
        junghoon.send("POST", play.path() + "/schedule/sessions", Map.of("date", today.plusDays(10).toString(), "startTime", "19:00", "endTime",
                "21:00"), 201);
        addStanding(play, 8);
        startSales(play);
        assertThat(badge(play)).isNull();

        jdbcTemplate.update("UPDATE quantity_zone_stock SET staff_reserved_count = 4 WHERE event_id = ?", play.id());
        assertThat(badge(play)).isNull();

        jdbcTemplate.update("UPDATE quantity_zone_stock SET sold_count = 2 WHERE event_id = ?", play.id());
        assertThat(badge(play)).isEqualTo("ALMOST_SOLD_OUT");
    }

    @Test
    @DisplayName("공연일순은 아직 예매할 수 있는 가장 가까운 회차부터 — 지난 회차와 취소된 회차는 차례에 쓰지 않는다")
    void nearestSessionFirst() throws Exception {
        TestEvent later = createPlay("먼저 시작했지만 다음 회차가 먼 공연 " + suffix, 100, today.plusDays(1), today.plusDays(2), today.plusDays(30));
        startSales(later);
        jdbcTemplate.update("UPDATE event_date SET calendar_date = ? WHERE event_id = ? AND calendar_date = ?", today.minusDays(3), later.id(),
                today.plusDays(1));
        jdbcTemplate.update("UPDATE event_session SET cancelled_at = now() WHERE id = ?", sessionOn(later, today.plusDays(2)));
        TestEvent sooner = createPlay("다음 주 공연 " + suffix, 100, today.plusDays(7));
        startSales(sooner);

        assertThat(titles(list(""))).containsExactly("다음 주 공연 " + suffix, "먼저 시작했지만 다음 회차가 먼 공연 " + suffix);
    }

    @Test
    @DisplayName("최신 등록순은 판매 시작을 늦게 누른 행사부터 — 먼저 만들었어도 나중에 시작했으면 앞이다")
    void newestSalesStartFirst() throws Exception {
        TestEvent createdFirst = createPlay("먼저 만든 공연 " + suffix, 100, today.plusDays(7));
        TestEvent createdSecond = createPlay("나중에 만든 공연 " + suffix, 100, today.plusDays(9));
        startSales(createdSecond);
        startSales(createdFirst);

        assertThat(titles(list("&sort=NEWEST"))).containsExactly("먼저 만든 공연 " + suffix, "나중에 만든 공연 " + suffix);
    }

    @Test
    @DisplayName("유형과 카테고리로 거르고, '기타'는 장르명을 적은 행사만 고른다")
    void filters() throws Exception {
        TestEvent play = onSale("연극");
        TestEvent reading = createPlay("낭독극 " + suffix, 100, today.plusDays(8));
        jdbcTemplate.update("UPDATE event SET category_id = NULL, genre_name = '낭독극' WHERE id = ?", reading.id());
        startSales(reading);
        TestEvent exhibition = createEvent("사진전 " + suffix, "EXHIBITION", "사진");
        junghoon.send("PUT", exhibition.path() + "/schedule/session-mode", Map.of("sessionMode", "ALL_DAY", "defaultOperatingHours",
                Map.of("openTime", "10:00", "closeTime", "19:00")), 200);
        junghoon.send("POST", exhibition.path() + "/schedule/dates", Map.of("date", today.plusDays(5).toString()), 201);
        addStanding(exhibition, 50);
        startSales(exhibition);

        assertThat(titles(list(""))).hasSize(3);
        assertThat(titles(list("&type=EXHIBITION"))).containsExactly("사진전 " + suffix);
        assertThat(titles(list("&type=PERFORMANCE&category=" + encode("연극")))).containsExactly("연극 " + suffix);
        assertThat(titles(list("&type=PERFORMANCE&category=" + encode("기타")))).containsExactly("낭독극 " + suffix);
        assertThat(titles(list("&type=FESTIVAL"))).isEmpty();
        assertThat(play.publicAddress()).hasSize(32);
        assertThat(visitor.get("/api/public/event-categories").get("types")).hasSize(3);
    }

    @Test
    @DisplayName("검색은 행사명과 주최자명에서 찾고, 대소문자를 가리지 않고, 기호를 글자 그대로 본다")
    void search() throws Exception {
        TestEvent band = createPlay("Dawn Band 100% " + suffix, 100, today.plusDays(7));
        startSales(band);

        assertThat(titles("/api/public/events?keyword=" + encode("dawn band 100% " + suffix))).hasSize(1);
        assertThat(titles("/api/public/events?keyword=" + encode("  극단 새벽 " + suffix + " "))).hasSize(1);
        assertThat(titles("/api/public/events?keyword=" + encode("Dawn_Band 100% " + suffix))).isEmpty();
        JsonNode refused = visitor.send("GET", "/api/public/events?keyword=" + "a".repeat(101), null, 400);
        assertThat(refused.get("fieldErrors").get(0).get("field").asString()).isEqualTo("keyword");
    }

    @Test
    @DisplayName("한 쪽에 20개씩 나오고, 다음 쪽이 겹치거나 빠지지 않고 이어진다")
    void pages() throws Exception {
        TestEvent play = onSale("원본");
        for (int copy = 0; copy < 21; copy++) {
            copyListedEvent(play, "%02d ".formatted(copy) + suffix, ADDRESS_FILLER + "%02d".formatted(copy));
        }

        JsonNode first = visitor.get(list(""));
        JsonNode second = visitor.get(list("&page=2"));

        assertThat(first.get("totalCount").asInt()).isEqualTo(22);
        assertThat(first.get("events")).hasSize(20);
        assertThat(first.get("hasNext").asBoolean()).isTrue();
        assertThat(second.get("events")).hasSize(2);
        assertThat(second.get("hasNext").asBoolean()).isFalse();
        assertThat(Stream.concat(first.get("events").valueStream(), second.get("events").valueStream())
                .map(card -> card.get("publicAddress").asString())).doesNotHaveDuplicates().hasSize(22);
        assertThat(visitor.get(list("&page=3")).get("events")).isEmpty();
        visitor.send("GET", list("&page=0"), null, 400);
    }

    private static final String ADDRESS_FILLER = "c".repeat(22);

    /** 원본과 날짜가 같은 행사 하나를 표에 바로 넣는다 — 스무 개를 API로 만들면 느리다. */
    private void copyListedEvent(TestEvent source, String title, String addressPrefix) {
        long id = queryLong("""
                INSERT INTO event (organizer_id, public_address, status, title, event_type, category_id, introduction, venue_name, venue_address,
                    visibility, booking_close_lead_minutes, checkin_open_lead_minutes, max_seats_per_selection, session_choice, reentry, minimum_age,
                    booking_opened_at, wizard_progress_step, last_modified_at)
                SELECT organizer_id, ?, status, ?, event_type, category_id, introduction, venue_name, venue_address, visibility,
                    booking_close_lead_minutes, checkin_open_lead_minutes, max_seats_per_selection, session_choice, reentry, minimum_age,
                    booking_opened_at, wizard_progress_step, last_modified_at
                FROM event WHERE id = ? RETURNING id""", addressPrefix + suffix, title, source.id());
        jdbcTemplate.update("INSERT INTO event_schedule (event_id, session_mode) VALUES (?, 'TIMED')", id);
        long date = queryLong("INSERT INTO event_date (event_id, calendar_date) VALUES (?, ?) RETURNING id", id, today.plusDays(10));
        jdbcTemplate.update("INSERT INTO event_session (event_id, date_id, start_time, price_adjustment_kind) VALUES (?, ?, '19:00', 'NONE')", id,
                date);
    }

    private TestEvent onSale(String title) throws Exception {
        TestEvent play = createPlay(title + " " + suffix, 100, today.plusDays(10));
        startSales(play);
        return play;
    }

    private String badge(TestEvent event) throws Exception {
        for (JsonNode card : visitor.get(list("")).get("events")) {
            if (card.get("publicAddress").asString().equals(event.publicAddress())) {
                return card.get("badge").isNull() ? null : card.get("badge").asString();
            }
        }
        throw new AssertionError("목록에 없는 행사: " + event);
    }

    private List<String> titles(String path) throws Exception {
        return visitor.get(path).get("events").valueStream().map(card -> card.get("title").asString()).toList();
    }

    /** 이 테스트가 만든 행사만 — 제목에 넣은 말로 거른다. */
    private String list(String conditions) {
        return "/api/public/events?keyword=" + suffix + conditions;
    }

    private static String encode(String text) {
        return URLEncoder.encode(text, StandardCharsets.UTF_8);
    }
}
