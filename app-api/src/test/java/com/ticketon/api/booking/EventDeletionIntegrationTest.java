package com.ticketon.api.booking;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** 행사 삭제(#66)를 서버 전체와 진짜 PostgreSQL로 본다 — 박정훈이 가격을 잘못 넣고 판매를 시작했다. */
@DisplayName("행사 삭제 — 티켓이 한 번도 없었을 때 (진짜 PostgreSQL)")
class EventDeletionIntegrationTest extends BoughtTicketsTestSupport {

    @Container
    @ServiceConnection
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    /** 박정훈이 소유권을 다른 사람에게 넘기고 운영자로 남는다. */
    private void handOverOwnership() {
        jdbcTemplate.update("""
                UPDATE staff_membership SET role = 'OPERATOR'
                WHERE organizer_id = (SELECT organizer_id FROM event WHERE id = ?)""", eventId);
        String email = "owner-" + eventId + "@example.com";
        jdbcTemplate.update("""
                WITH owner AS (
                    INSERT INTO staff_account (status, name, nickname, email, email_lowercase, password_hash, signed_up_at,
                        email_verified_at)
                    VALUES ('ACTIVE', '김새벽', ?, ?, ?, ?, now(), now()) RETURNING id)
                INSERT INTO staff_membership (organizer_id, staff_account_id, role, started_at)
                SELECT event.organizer_id, owner.id, 'OWNER', now() FROM event, owner WHERE event.id = ?""",
                "새벽" + eventId, email, email, passwordHash(), eventId);
    }

    private String refuse(int status) throws Exception {
        return junghoon.send("DELETE", eventPath, null, status).get("code").asString();
    }

    @Test
    @DisplayName("판매 중이어도 아직 0건이면 소유자가 지운다 — 목록과 공개 목록에서 빠지고, 공유한 링크는 삭제된 행사라고 알리고, 기록이 남는다")
    void onSaleWithoutTickets() throws Exception {
        openSales();
        Browser seoyeon = audience();
        long emptyHold = start(seoyeon, saturday).get("holdId").asLong();
        assertThat(seoyeon.send("GET", "/api/public/events", null, 200).toString()).contains(publicAddress);

        junghoon.send("DELETE", eventPath, null, 204);

        assertThat(refuse(404)).isEqualTo("EVENT_NOT_FOUND");
        assertThat(junghoon.send("GET", eventPath.substring(0, eventPath.lastIndexOf('/')), null, 200).toString()).doesNotContain("새벽의 끝");
        assertThat(seoyeon.send("GET", "/api/public/events", null, 200).toString()).doesNotContain(publicAddress);
        assertThat(seoyeon.send("GET", "/api/public/events/" + publicAddress, null, 404).get("code").asString()).isEqualTo("EVENT_DELETED");
        String holdPath = "/api/audience/seat-holds/" + emptyHold;
        assertThat(seoyeon.send("GET", holdPath, null, 404).get("code").asString()).isEqualTo("EVENT_NOT_FOUND");
        seoyeon.send("PUT", seatPath(emptyHold, seats.getFirst()), null, 404);
        assertThat(jdbcTemplate.queryForObject("SELECT summary FROM staff_operation_record WHERE target_id = ? ORDER BY id DESC LIMIT 1",
                String.class, eventId)).isEqualTo("행사 삭제 · 새벽의 끝");
    }

    @Test
    @DisplayName("작성 중인 행사는 운영자도 지우고, 판매를 시작한 행사는 소유자만 지운다")
    void whoDeletes() throws Exception {
        handOverOwnership();
        jdbcTemplate.update("UPDATE event SET status = 'AWAITING_OPEN', booking_opens_at = now() + interval '7 days' WHERE id = ?",
                eventId);
        assertThat(refuse(403)).isEqualTo("OWNER_ONLY_ACTION");

        jdbcTemplate.update("UPDATE event SET status = 'DRAFT' WHERE id = ?", eventId);
        junghoon.send("DELETE", eventPath, null, 204);
    }

    @Test
    @DisplayName("결제하는 관객이 있는 동안은 막고, 한 장이라도 팔렸으면 전부 취소됐어도 지우지 못한다")
    void bookedOrSold() throws Exception {
        openSales();
        Browser seoyeon = audience();
        long hold = holdSeats(seoyeon, 1);
        assertThat(refuse(409)).isEqualTo("EVENT_BEING_BOOKED");

        buy(seoyeon, hold);
        jdbcTemplate.update("UPDATE ticket SET cancelled_at = now(), cancellation_reason = 'AUDIENCE_CANCELLATION' WHERE event_id = ?",
                eventId);
        assertThat(refuse(409)).isEqualTo("EVENT_HAD_TICKETS");
    }

    @Test
    @DisplayName("초대권을 모두 회수했어도 링크가 이미 나갔으므로 지우지 못한다")
    void recalledInvitation() throws Exception {
        List<Long> pressSeat = seats.subList(0, 1);
        junghoon.send("PUT", eventPath + "/staff-seats/exclusion", Map.of("seatIds", pressSeat, "excluded", true), 200);
        openSales();
        junghoon.send("POST", eventPath + "/invitations", Map.of("kind", "GROUP", "sessionIds", List.of(saturday), "delivery", "COPY_LINK",
                "guests", List.of(Map.of("recipient", "기자석", "seatIds", pressSeat))), 201);
        long invitation = count("SELECT id FROM invitation WHERE event_id = ?");
        junghoon.send("POST", eventPath + "/invitations/" + invitation + "/recall", Map.of(), 204);

        assertThat(refuse(409)).isEqualTo("EVENT_HAD_TICKETS");
    }
}
