package com.ticketon.api.checkin;

import static org.assertj.core.api.Assertions.assertThat;

import com.ticketon.application.checkin.port.in.PurgeExpiredEntryRecordsUseCase;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

/** 입장 현황과 30일 뒤 삭제(#95 · #117 완료 조건). Docker가 없는 환경에서는 건너뛴다. */
@DisplayName("입장 현황 (진짜 PostgreSQL · 실제 서버)")
class EntryStatusIntegrationTest extends CheckinTestSupport {

    @Container
    @ServiceConnection
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    @Autowired
    private PurgeExpiredEntryRecordsUseCase purgeExpiredEntryRecordsUseCase;

    @Test
    @DisplayName("입장률은 들어온 티켓을 한 번만 세고, 입구별과 시간대별의 합이 입장한 수와 같다. 목록에 이름은 없고 검표 계정은 볼 수 없다")
    void counts() throws Exception {
        Browser tablet = busyEvening();

        JsonNode status = junghoon.send("GET", entryStatus(), null, 200);

        JsonNode selected = status.get("selected");
        assertThat(selected.get("sessionId").asLong()).isEqualTo(saturday);
        assertThat(selected.get("enteredCount").asInt()).isEqualTo(2);
        assertThat(selected.get("bookedTicketCount").asInt()).isEqualTo(3);
        assertThat(selected.get("bookedEntryRatePercent").asInt()).isEqualTo(67);
        assertThat(selected.get("forcedCount").asInt()).isEqualTo(1);
        assertThat(selected.get("ticketlessHeadCount").asInt()).isEqualTo(3);
        assertThat(selected.get("ticketlessEntryCount").asInt()).isEqualTo(2);
        assertThat(selected.get("entrances")).extracting(entrance -> entrance.get("name").asString() + entrance.get("enteredCount").asInt())
                .containsExactly("정문1", "옆문1");
        assertThat(selected.get("timeline")).extracting(bar -> bar.get("startsAt").asString().substring(11, 16) + " " + bar.get("enteredCount"))
                .containsExactly("18:30 1", "19:00 0", "19:30 1");
        assertThat(selected.get("forcedEntries")).singleElement()
                .satisfies(entry -> assertThat(entry.get("ticketLabel").asString()).isEqualTo("R석 1열 1번"));
        assertThat(selected.get("ticketlessEntries")).extracting(entry -> entry.get("reason").asString())
                .containsExactly("폰이 꺼짐", "기타 · 배우 가족");
        assertThat(status.toString()).doesNotContain("김서연");

        assertThat(junghoon.send("GET", entryStatus() + "/today-entrances", null, 200).get("entrances")).hasSize(2);
        assertThat(tablet.exchange("GET", entryStatus(), null).statusCode()).isIn(401, 403);
        assertThat(audience().exchange("GET", entryStatus(), null).statusCode()).isIn(401, 403);
    }

    @Test
    @DisplayName("행사가 끝난 날부터 30일까지는 기록이 남고, 그 뒤에는 지워지지만 숫자는 그대로다. 다시 돌아도 같다")
    void purgesRecordsKeepingNumbers() throws Exception {
        busyEvening();
        CLOCK.moveTo(LocalDateTime.of(2027, 6, 8, 4, 0));
        assertThat(purgeExpiredEntryRecordsUseCase.purgeExpiredEntryRecords()).doesNotContain(eventId);
        JsonNode before = junghoon.send("GET", entryStatus() + "?sessionId=" + saturday, null, 200).get("selected");
        assertThat(entries()).hasSize(3);

        CLOCK.moveTo(LocalDateTime.of(2027, 6, 9, 4, 0));
        assertThat(purgeExpiredEntryRecordsUseCase.purgeExpiredEntryRecords()).contains(eventId);
        assertThat(purgeExpiredEntryRecordsUseCase.purgeExpiredEntryRecords()).isEmpty();

        assertThat(entries()).isEmpty();
        assertThat(count("SELECT count(*) FROM ticketless_entry WHERE event_id = ?")).isZero();
        JsonNode after = junghoon.send("GET", entryStatus() + "?sessionId=" + saturday, null, 200).get("selected");
        assertThat(after.get("recordsDeleted").asBoolean()).isTrue();
        assertThat(after.get("forcedEntries")).isEmpty();
        assertThat(after.get("ticketlessEntries")).isEmpty();
        List<String> lists = List.of("recordsDeleted", "forcedEntries", "ticketlessEntries");
        assertThat(((ObjectNode) after).remove(lists)).isEqualTo(((ObjectNode) before).remove(lists));
    }

    /** 석 장 중 두 장이 들어온 토요일 저녁 — 정문 18:30, 같은 표를 옆문에서 강제 통과, 옆문 19:40, 티켓 없이 세 명. */
    private Browser busyEvening() throws Exception {
        List<String> qrs = buySaturdaySeats(3);
        JsonNode account = issueAccount();
        CLOCK.moveTo(SATURDAY_DOORS);
        Browser main = tablet(account, mainGate);
        Browser side = tablet(account, sideGate);
        scan(main, qrs.get(0), false);
        scan(side, qrs.get(0), true);
        CLOCK.moveTo(LocalDateTime.of(2027, 5, 8, 19, 40));
        scan(side, qrs.get(1), false);
        openAsStaff(junghoon, mainGate);
        junghoon.send("POST", "/api/checkin/ticketless-entries", Map.of("headCount", 2, "reason", "PHONE_OFF"), 201);
        junghoon.send("POST", "/api/checkin/ticketless-entries", Map.of("headCount", 1, "reason", "OTHER", "reasonDetail", "배우 가족"), 201);
        return main;
    }

    private String entryStatus() {
        return eventPath + "/entry-status";
    }
}
