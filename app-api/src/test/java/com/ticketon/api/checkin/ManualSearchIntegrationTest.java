package com.ticketon.api.checkin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;

/** 수동 검색과 티켓 없이 입장 처리(#93 · #94 완료 조건). Docker가 없는 환경에서는 건너뛴다. */
@DisplayName("수동 검색과 티켓 없이 입장 처리 (진짜 PostgreSQL · 실제 서버)")
class ManualSearchIntegrationTest extends CheckinTestSupport {

    @Container
    @ServiceConnection
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    private static final Map<String, Object> PHONE_OFF = Map.of("headCount", 2, "reason", "PHONE_OFF");

    @Test
    @DisplayName("이름과 뒷 4자리로 한 사람을 찾으면 그 사람의 표를 모두 보인다. 이름과 번호는 응답에 없고, 입장 처리하면 수동 검색으로 기록된다")
    void findsOnePerson() throws Exception {
        String phoneNumber = holderOf(buySaturdaySeats(2), "김 서연");
        Browser tablet = openedTablet();

        JsonNode found = search(tablet, "김서연", phoneNumber.substring(7), null);

        assertThat(found.get("step").asString()).isEqualTo("FOUND");
        assertThat(found.get("asksPhoneNumber").asBoolean()).isFalse();
        assertThat(found.get("tickets")).extracting(ticket -> ticket.get("headline").asString()).containsExactly("1열 1번", "1열 2번");
        // 티켓 번호는 무작위 숫자라 뒷 4자리와 우연히 겹칠 수 있어 빼고 본다
        assertThat(found.toString().replaceAll("\"ticketNumber\":\"[^\"]*\"", "")).doesNotContain("서연", phoneNumber, phoneNumber.substring(7));

        long ticketId = found.get("tickets").get(1).get("ticketId").asLong();
        Map<String, Object> entry = Map.of("ticketId", ticketId, "force", false);
        assertThat(tablet.send("POST", "/api/checkin/manual-entries", entry, 200).get("result").asString()).isEqualTo("ADMITTED");
        assertThat(tablet.send("POST", "/api/checkin/manual-entries", entry, 200).get("result").asString()).isEqualTo("ALREADY_ENTERED");
        assertThat(entries()).singleElement().satisfies(record -> {
            assertThat(record).containsEntry("method", "MANUAL_SEARCH").containsEntry("ticket_id", ticketId);
        });
        assertThat(search(tablet, "김서연", phoneNumber.substring(7), null).get("tickets"))
                .extracting(ticket -> ticket.get("entered").asBoolean()).containsExactly(false, true);
    }

    @Test
    @DisplayName("이름과 뒷 4자리가 같은 사람이 여럿이면 목록 없이 전화번호 전체를 묻고, 넣으면 한 사람의 표만 나온다")
    void severalPeople() throws Exception {
        String first = holderOf(buySaturdaySeats(1), "박지민");
        Browser another = audience();
        long hold = start(another, saturday).get("holdId").asLong();
        another.send("PUT", seatPath(hold, seats.get(1)), null, 200);
        String second = holderOf(qrsOf(buy(another, hold)), "박지민");
        String other = "0109999" + first.substring(7);
        jdbcTemplate.update("UPDATE audience_account SET phone_number = ? WHERE phone_number = ?", other, second);
        Browser tablet = openedTablet();

        JsonNode several = search(tablet, "박지민", first.substring(7), null);
        assertThat(several.get("step").asString()).isEqualTo("SEVERAL_PEOPLE");
        assertThat(several.get("message").asString()).isEqualTo("같은 조건으로 찾은 분이 여러 명입니다. 전화번호 전체를 입력해 주세요.");
        assertThat(several.get("tickets")).isEmpty();

        assertThat(search(tablet, "박지민", first.substring(7), other).get("tickets")).hasSize(1);
    }

    @Test
    @DisplayName("가입할 때 이름을 잘못 적었으면 이름으로는 없고 전화번호 전체로 찾는다. 그래도 없거나 취소한 표뿐이면 책임자를 부르게 한다")
    void findsByPhoneNumber() throws Exception {
        List<String> qrs = buySaturdaySeats(1);
        String phoneNumber = holderOf(qrs, "철수킴");
        Browser tablet = openedTablet();

        JsonNode notFound = search(tablet, "김철수", phoneNumber.substring(7), null);
        assertThat(notFound.get("step").asString()).isEqualTo("NOT_FOUND_BY_NAME");
        assertThat(notFound.get("asksPhoneNumber").asBoolean()).isTrue();
        String hyphened = phoneNumber.substring(0, 3) + "-" + phoneNumber.substring(3, 7) + "-" + phoneNumber.substring(7);
        assertThat(search(tablet, "김철수", phoneNumber.substring(7), hyphened).get("step").asString()).isEqualTo("FOUND");

        jdbcTemplate.update("UPDATE ticket SET cancelled_at = now(), cancellation_reason = 'AUDIENCE_CANCELLATION' WHERE qr_key = ?", qrs.getFirst());
        JsonNode gone = search(tablet, "김철수", phoneNumber.substring(7), phoneNumber);
        assertThat(gone.get("step").asString()).isEqualTo("NOT_FOUND");
        assertThat(gone.get("message").asString()).isEqualTo("찾지 못했습니다. 현장 책임자를 불러 주세요.");

        tablet.send("POST", "/api/checkin/manual-searches", Map.of("name", " ", "lastFourDigits", "12a"), 400);
        tablet.send("POST", "/api/checkin/manual-searches", Map.of("name", "김철수", "lastFourDigits", "1234", "phoneNumber", "0101"), 400);
    }

    @Test
    @DisplayName("초대권도 받는 사람과 연락처로 찾는다. 예매한 사람과 번호가 같으면 한 사람이라 표가 함께 나오고, 회수하거나 연락처가 없으면 나오지 않는다")
    void findsInvitations() throws Exception {
        List<Long> staffSeats = seats.subList(1, 4);
        junghoon.send("PUT", eventPath + "/staff-seats/exclusion", Map.of("seatIds", staffSeats, "excluded", true), 200);
        String phoneNumber = holderOf(buySaturdaySeats(1), "김평론");
        String lastFourDigits = phoneNumber.substring(7);
        long invitation = invite("김 평론", phoneNumber, staffSeats.get(0));
        invite("이기자", "01033334444", staffSeats.get(1));
        invite("○○기업", null, staffSeats.get(2));
        Browser tablet = openedTablet();

        JsonNode found = search(tablet, "김평론", lastFourDigits, null);
        assertThat(found.get("tickets")).extracting(ticket -> ticket.get("headline").asString()).containsExactly("1열 1번", "1열 2번");
        JsonNode reporter = search(tablet, "이기자", "4444", null).get("tickets");
        assertThat(reporter).hasSize(1);
        assertThat(tablet.send("POST", "/api/checkin/manual-entries",
                Map.of("ticketId", reporter.get(0).get("ticketId").asLong(), "force", false), 200).get("result").asString()).isEqualTo("ADMITTED");
        assertThat(search(tablet, "○○기업", "0000", null).get("tickets")).isEmpty();

        junghoon.send("POST", eventPath + "/invitations/" + invitation + "/recall", Map.of(), 204);
        assertThat(search(tablet, "김평론", lastFourDigits, null).get("tickets")).hasSize(1);
    }

    private long invite(String recipient, String phoneNumber, long seatId) throws Exception {
        Map<String, Object> guest = new HashMap<>(Map.of("recipient", recipient, "seatIds", List.of(seatId)));
        if (phoneNumber != null) {
            guest.put("phoneNumber", phoneNumber);
        }
        return junghoon.send("POST", eventPath + "/invitations",
                Map.of("kind", "GROUP", "sessionIds", List.of(saturday), "delivery", "COPY_LINK", "guests", List.of(guest)), 201)
                .get("invitations").get(0).get("invitationId").asLong();
    }

    @Test
    @DisplayName("티켓 없이 입장 처리는 운영진만 한다. 오늘 회차에 인원과 사유, 입구, 처리한 운영진이 남고 관객 이름 칸은 없다")
    void ticketlessEntry() throws Exception {
        openSales();
        Browser tablet = openedTablet();
        assertThat(tablet.send("POST", "/api/checkin/ticketless-entries", PHONE_OFF, 403).get("code").asString())
                .isEqualTo("TICKETLESS_ENTRY_STAFF_ONLY");

        openAsStaff(junghoon, sideGate);
        junghoon.send("POST", "/api/checkin/ticketless-entries", PHONE_OFF, 201);
        junghoon.send("POST", "/api/checkin/ticketless-entries", Map.of("headCount", 1, "reason", "OTHER", "reasonDetail", " 배우 가족 "), 201);

        assertThat(junghoon.send("POST", "/api/checkin/ticketless-entries", Map.of("headCount", 1, "reason", "OTHER"), 409).get("code").asString())
                .isEqualTo("TICKETLESS_ENTRY_REASON_REQUIRED");
        assertThat(junghoon.send("POST", "/api/checkin/ticketless-entries", Map.of("headCount", 0, "reason", "NOT_FOUND"), 409).get("code")
                .asString()).isEqualTo("TICKETLESS_ENTRY_HEAD_COUNT_OUT_OF_RANGE");

        List<Map<String, Object>> records = jdbcTemplate.queryForList("SELECT * FROM ticketless_entry WHERE event_id = ? ORDER BY id", eventId);
        assertThat(records).hasSize(2).allSatisfy(record -> {
            assertThat(record).containsEntry("session_id", saturday).containsEntry("entrance_id", sideGate);
            assertThat(record.get("staff_account_id")).isNotNull();
            assertThat(record.keySet()).noneMatch(column -> column.contains("name"));
        });
        assertThat(records).extracting(record -> record.get("head_count"), record -> record.get("reason_detail"))
                .containsExactly(tuple(2, null), tuple(1, "배우 가족"));

        CLOCK.moveTo(SATURDAY_DOORS.minusDays(1));
        assertThat(junghoon.send("POST", "/api/checkin/ticketless-entries", PHONE_OFF, 409).get("code").asString())
                .isEqualTo("TICKETLESS_ENTRY_NO_SESSION_TODAY");
    }

    private Browser openedTablet() throws Exception {
        CLOCK.moveTo(SATURDAY_DOORS);
        return tablet(issueAccount(), mainGate);
    }

    /** 그 표를 산 계정의 이름을 바꾸고 전화번호를 돌려준다. */
    private String holderOf(List<String> qrs, String name) {
        return jdbcTemplate.queryForObject("""
                UPDATE audience_account SET name = ?
                WHERE id = (SELECT booking.audience_account_id FROM ticket JOIN booking ON booking.id = ticket.parent_id WHERE qr_key = ?)
                RETURNING phone_number""", String.class, name, qrs.getFirst());
    }

    private static JsonNode search(Browser tablet, String name, String lastFourDigits, String phoneNumber) throws Exception {
        Map<String, Object> request = new HashMap<>(Map.of("name", name, "lastFourDigits", lastFourDigits));
        if (phoneNumber != null) {
            request.put("phoneNumber", phoneNumber);
        }
        return tablet.send("POST", "/api/checkin/manual-searches", request, 200);
    }
}
