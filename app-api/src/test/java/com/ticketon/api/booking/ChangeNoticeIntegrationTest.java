package com.ticketon.api.booking;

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

/** "예매자에게 알릴까요?"(#110 #111)를 서버 전체와 진짜 PostgreSQL로 본다 — 서윤이 '1층' 좌석 두 장을 샀다. */
@DisplayName("행사 정보 변경 알림 — 알릴지 고르기 (진짜 PostgreSQL)")
class ChangeNoticeIntegrationTest extends BoughtTicketsTestSupport {

    @Container
    @ServiceConnection
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    private static final String INTRODUCTION = "가을밤에 어울리는 어쿠스틱 공연입니다.";

    private long block;

    @BeforeEach
    void seoyeonBuysTwoSeats() throws Exception {
        save("새벽의 끝", INTRODUCTION, "", 200);
        openSales();
        Browser seoyeon = audience();
        buy(seoyeon, holdSeats(seoyeon, 2));
        block = count("SELECT id FROM event_block WHERE event_id = ?");
        jdbcTemplate.update("DELETE FROM notification_send_record");
    }

    private JsonNode save(String title, String introduction, String query, int status) throws Exception {
        return junghoon.send("PUT", eventPath + "/basic-information" + query, Map.of("title", title, "type", "PERFORMANCE",
                "categoryName", "연극", "introduction", introduction, "venueName", "홍대 롤링홀",
                "venueAddress", "서울 마포구 어울마당로 35"), status);
    }

    private JsonNode rename(String name, String query, int status) throws Exception {
        return junghoon.send("PUT", eventPath + "/blocks/" + block + "/name" + query, Map.of("name", name), status);
    }

    private List<String> sentChannels() {
        return jdbcTemplate.queryForList("""
                SELECT channel FROM notification_send_record WHERE kind = 'EVENT_INFORMATION_CHANGED' ORDER BY channel""", String.class);
    }

    private List<Boolean> noticeSentOf(String target) {
        return jdbcTemplate.queryForList("""
                SELECT notice_sent FROM event_change_history WHERE event_id = ? AND target = ? AND previous_content IS NOT NULL
                ORDER BY id""", Boolean.class, eventId, target);
    }

    @Test
    @DisplayName("제목은 알릴지 고르지 않으면 저장하지 않고 비교와 예매자 수를 주고, 고른 대로 보내고 이력에 남긴다")
    void title() throws Exception {
        JsonNode asked = save("새벽의 시작", INTRODUCTION, "", 409);

        assertThat(asked.get("code").asString()).isEqualTo("CHANGE_NOTICE_REQUIRED");
        assertThat(asked.get("audienceCount").asInt()).isEqualTo(1);
        assertThat(asked.get("changes")).singleElement().satisfies(change -> {
            assertThat(change.get("target").asString()).isEqualTo("TITLE");
            assertThat(change.get("before").asString()).isEqualTo("새벽의 끝");
            assertThat(change.get("after").asString()).isEqualTo("새벽의 시작");
        });
        assertThat(jdbcTemplate.queryForObject("SELECT title FROM event WHERE id = ?", String.class, eventId)).isEqualTo("새벽의 끝");
        assertThat(noticeSentOf("TITLE")).isEmpty();

        save("새벽의 시작", INTRODUCTION, "?changeNotice=DO_NOT_NOTIFY", 200);
        assertThat(sentChannels()).isEmpty();

        save("새벽의 끝에서", INTRODUCTION, "?changeNotice=NOTIFY", 200);
        assertThat(sentChannels()).containsExactly("EMAIL", "SMS");
        assertThat(noticeSentOf("TITLE")).containsExactly(false, true);
    }

    @Test
    @DisplayName("소개 글은 20자까지 조용히 저장하고 넘으면 묻는다. 예매가 모두 취소됐으면 묻지 않는다")
    void introduction() throws Exception {
        save("새벽의 끝", INTRODUCTION + "가".repeat(20), "", 200);
        assertThat(save("새벽의 끝", INTRODUCTION + "나".repeat(41), "", 409).get("changes").get(0).get("target").asString())
                .isEqualTo("INTRODUCTION");
        assertThat(noticeSentOf("INTRODUCTION")).containsExactly(false);

        jdbcTemplate.update("UPDATE ticket SET cancelled_at = now(), cancellation_reason = 'AUDIENCE_CANCELLATION' WHERE event_id = ?",
                eventId);
        save("새벽의 시작", INTRODUCTION + "나".repeat(41), "", 200);
        assertThat(sentChannels()).isEmpty();
    }

    @Test
    @DisplayName("팔린 좌석이 있는 블록의 이름은 묻고 이력을 남기지 않는다. 팔린 좌석이 없는 블록은 그냥 바꾼다")
    void blockName() throws Exception {
        String histories = "SELECT count(*) FROM event_change_history WHERE event_id = ?";
        long before = count(histories);

        assertThat(rename("A홀", "", 409).get("changes").get(0).get("target").asString()).isEqualTo("BLOCK_NAME");
        rename("A홀", "?changeNotice=NOTIFY", 200);
        assertThat(sentChannels()).containsExactly("EMAIL", "SMS");
        assertThat(count(histories)).isEqualTo(before);

        jdbcTemplate.update("UPDATE ticket SET cancelled_at = now(), cancellation_reason = 'AUDIENCE_CANCELLATION' WHERE event_id = ?",
                eventId);
        rename("B홀", "", 200);
    }
}
