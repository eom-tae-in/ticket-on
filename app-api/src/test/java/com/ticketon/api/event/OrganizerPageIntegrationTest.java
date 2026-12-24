package com.ticketon.api.event;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;

/** 주최자 페이지를 실제 HTTP로 본다 — 소개와 운영진, 보이는 행사와 빠지는 행사, 닫힌 주최자(#63 완료 조건). */
@DisplayName("주최자 페이지 (진짜 PostgreSQL · 실제 서버)")
class OrganizerPageIntegrationTest extends PublicEventTestSupport {

    @Container
    @ServiceConnection
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    private Browser visitor;

    @BeforeEach
    void openVisitor() {
        visitor = new Browser();
    }

    @Test
    @DisplayName("로그인하지 않아도 이름 · 소개 · SNS · 운영진 닉네임을 본다 — 소유자가 먼저다")
    void profile() throws Exception {
        junghoon.send("PUT", "/api/organizer/organizers/" + organizerId + "/public-profile", Map.of("introduction", "대학로 극단입니다.", "snsLinks",
                List.of("https://instagram.com/dawn")), 200);
        String email = "operator-" + suffix + "@example.com";
        long operator = queryLong("""
                INSERT INTO staff_account (status, name, nickname, email, email_lowercase, password_hash, signed_up_at, email_verified_at)
                SELECT 'ACTIVE', '이지은', ?, ?, ?, password_hash, now() - interval '30 days', now() - interval '30 days'
                FROM staff_account LIMIT 1 RETURNING id""", "지은" + suffix, email, email);
        jdbcTemplate.update("INSERT INTO staff_membership (organizer_id, staff_account_id, role, started_at) VALUES (?, ?, 'OPERATOR', now())",
                organizerId, operator);

        JsonNode page = page();

        assertThat(page.get("name").asString()).isEqualTo(organizerName);
        assertThat(page.get("introduction").asString()).isEqualTo("대학로 극단입니다.");
        assertThat(page.get("snsLinks")).extracting(JsonNode::asString).containsExactly("https://instagram.com/dawn");
        assertThat(page.get("logoUrl").isNull()).isTrue();
        assertThat(page.get("avatar").get("initial").asString()).isEqualTo("극");
        assertThat(page.get("closed").asBoolean()).isFalse();
        assertThat(page.get("staff")).extracting(staff -> staff.get("nickname").asString()).containsExactly("정훈" + suffix, "지은" + suffix);
        assertThat(page.get("staff")).extracting(staff -> staff.get("role").asString()).containsExactly("OWNER", "OPERATOR");
        assertThat(page.toString()).doesNotContain("박정훈", "이지은", email);
    }

    @Test
    @DisplayName("진행 중은 가까운 날짜부터, 지난 행사는 최근 것부터 — 정산이 끝난 행사도 지난 행사다")
    void ongoingAndPast() throws Exception {
        onSale("늦은 공연", 20);
        onSale("이른 공연", 10);
        become(onSale("먼저 끝난 공연", 30), "SETTLED");
        become(onSale("나중에 끝난 공연", 40), "ENDED");

        JsonNode page = page();

        assertThat(titles(page, "ongoingEvents")).containsExactly("이른 공연", "늦은 공연");
        assertThat(titles(page, "pastEvents")).containsExactly("나중에 끝난 공연", "먼저 끝난 공연");
        JsonNode early = page.get("ongoingEvents").get(0);
        assertThat(early.get("firstDate").asString()).isEqualTo(today.plusDays(10).toString());
        assertThat(early.get("lastDate").asString()).isEqualTo(today.plusDays(11).toString());
        assertThat(early.get("venueName").asString()).isEqualTo("새벽 소극장");
        assertThat(early.get("posterUrl").asString()).isNotBlank();
        JsonNode event = visitor.get("/api/public/events/" + early.get("publicAddress").asString());
        assertThat(event.get("organizerId").asLong()).isEqualTo(organizerId);
        assertThat(event.get("organizerPastEventCount").asInt()).isEqualTo(2);
    }

    @Test
    @DisplayName("링크 전용 · 암호 보호 · 작성 중 · 삭제 · 페이지를 내린 · 전부 취소된 행사는 빠지고, 일부 회차만 취소된 행사는 남는다")
    void hiddenEvents() throws Exception {
        changeVisibility(onSale("링크 전용", 10), "LINK_ONLY");
        createPlay("작성 중", 10, today.plusDays(10));
        TestEvent deleted = onSale("삭제", 10);
        jdbcTemplate.update("UPDATE event SET deleted_at = now() WHERE id = ?", deleted.id());
        TestEvent takenDown = onSale("페이지 내림", 10);
        jdbcTemplate.update("INSERT INTO event_page_takedown (event_id, reason, taken_down_at) VALUES (?, '확인', now())", takenDown.id());
        TestEvent cancelled = onSale("전부 취소", 10);
        jdbcTemplate.update("UPDATE event_session SET cancelled_at = now() WHERE event_id = ?", cancelled.id());
        become(cancelled, "SETTLED");
        TestEvent partly = onSale("일부 취소", 10);
        jdbcTemplate.update("UPDATE event_session SET cancelled_at = now() WHERE id = ?", sessionOn(partly, today.plusDays(10)));

        JsonNode page = page();

        assertThat(titles(page, "ongoingEvents")).containsExactly("일부 취소");
        assertThat(titles(page, "pastEvents")).isEmpty();
        assertThat(page.get("ongoingEvents").get(0).get("firstDate").asString()).isEqualTo(today.plusDays(11).toString());
    }

    @Test
    @DisplayName("닫힌 주최자의 페이지는 활동 종료로 남고, 승인 전이거나 없는 주최자는 404다")
    void closedAndHidden() throws Exception {
        jdbcTemplate.update("UPDATE staff_membership SET ended_at = now() WHERE organizer_id = ?", organizerId);
        jdbcTemplate.update("UPDATE organizer SET status = 'CLOSED', closed_at = now() WHERE id = ?", organizerId);

        JsonNode page = page();

        assertThat(page.get("closed").asBoolean()).isTrue();
        assertThat(page.get("staff")).isEmpty();

        long underReview = queryLong("INSERT INTO organizer (name, status) VALUES (?, 'UNDER_REVIEW') RETURNING id", "심사 중 " + suffix);
        assertThat(visitor.send("GET", "/api/public/organizers/" + underReview, null, 404).get("code").asString())
                .isEqualTo("ORGANIZER_NOT_FOUND");
        visitor.send("GET", "/api/public/organizers/999999999", null, 404);
    }

    private JsonNode page() throws Exception {
        return visitor.get("/api/public/organizers/" + organizerId);
    }

    /** 이틀짜리 판매 중 행사 하나. */
    private TestEvent onSale(String title, int startsInDays) throws Exception {
        TestEvent event = createPlay(title, 10, today.plusDays(startsInDays), today.plusDays(startsInDays + 1L));
        startSales(event);
        return event;
    }

    private void become(TestEvent event, String status) {
        jdbcTemplate.update("UPDATE event SET status = ? WHERE id = ?", status, event.id());
    }

    private static List<String> titles(JsonNode page, String list) {
        return page.get(list).valueStream().map(event -> event.get("title").asString()).toList();
    }
}
