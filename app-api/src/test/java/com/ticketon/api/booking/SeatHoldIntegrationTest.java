package com.ticketon.api.booking;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;

/** 실제 HTTP 요청으로 좌석 · 매수 선택을 돌린다(#71 · #72 완료 조건). Docker가 없는 환경에서는 건너뛴다. */
@DisplayName("좌석 선점 — 좌석 · 매수 선택 (진짜 PostgreSQL · 실제 서버)")
class SeatHoldIntegrationTest extends SeatHoldTestSupport {

    @Container
    @ServiceConnection
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    @Test
    @DisplayName("두 관객이 같은 좌석을 동시에 누르면 한 명만 잡고, 진 쪽은 방금 다른 분이 선택했다는 답과 회색 좌석을 받는다")
    void sameSeatAtOnce() throws Exception {
        openSales();
        Browser seoyeon = audience();
        Browser friend = audience();
        long seoyeonHold = start(seoyeon, saturday).get("holdId").asLong();
        long friendHold = start(friend, saturday).get("holdId").asLong();

        for (long seat : seats.subList(0, 4)) {
            List<HttpResponse<String>> answers = atOnce(
                    () -> seoyeon.exchange("PUT", seatPath(seoyeonHold, seat), null),
                    () -> friend.exchange("PUT", seatPath(friendHold, seat), null));

            assertThat(answers).extracting(HttpResponse::statusCode).containsExactlyInAnyOrder(200, 409);
            HttpResponse<String> lost = answers.stream().filter(answer -> answer.statusCode() == 409).findFirst().orElseThrow();
            assertThat(jsonMapper.readTree(lost.body()).get("code").asString()).isEqualTo("SEAT_ALREADY_TAKEN");
            assertThat(jsonMapper.readTree(lost.body()).get("message").asString()).isEqualTo("방금 다른 분이 선택했습니다");
            boolean seoyeonLost = answers.getFirst().statusCode() == 409;
            assertThat(stateOf(seoyeon, seoyeonHold, seat)).isEqualTo(seoyeonLost ? "UNAVAILABLE" : "MINE");
            assertThat(stateOf(friend, friendHold, seat)).isEqualTo(seoyeonLost ? "MINE" : "UNAVAILABLE");
        }
        assertThat(heldSeats()).isEqualTo(4);
        assertThat(count("SELECT count(*) FROM seat_hold_ticket WHERE event_id = ?")).isEqualTo(4);
    }

    @Test
    @DisplayName("네 자리를 고른 뒤 다섯째 자리는 막히고, 하나를 놓으면 다시 고를 수 있다")
    void fifthSeat() throws Exception {
        openSales();
        Browser seoyeon = audience();
        long hold = start(seoyeon, saturday).get("holdId").asLong();
        for (long seat : seats.subList(0, 4)) {
            seoyeon.send("PUT", seatPath(hold, seat), null, 200);
        }

        assertThat(seoyeon.send("PUT", seatPath(hold, seats.get(4)), null, 409).get("code").asString())
                .isEqualTo("SEATS_PER_SELECTION_EXCEEDED");
        assertThat(heldSeats()).isEqualTo(4);

        assertThat(seoyeon.send("DELETE", seatPath(hold, seats.getFirst()), null, 200).get("totalPrice").asLong()).isEqualTo(150_000);
        JsonNode chosen = seoyeon.send("PUT", seatPath(hold, seats.get(4)), null, 200);

        assertThat(chosen.get("tickets")).hasSize(4);
        assertThat(chosen.get("totalPrice").asLong()).isEqualTo(200_000);
        assertThat(chosen.get("secondsLeft").asLong()).isBetween(500L, 600L);
        assertThat(heldSeats()).isEqualTo(4);
        assertThat(seoyeon.send("PUT", seatPath(hold, seats.get(4)), null, 200).get("tickets")).hasSize(4);
    }

    @Test
    @DisplayName("세 자리 남은 수량형 구역에서 4매는 막히고 3매는 된다. 좌석과 수량형은 섞지 않는다")
    void quantityWithinRemaining() throws Exception {
        openSales();
        Browser seoyeon = audience();
        long hold = start(seoyeon, saturday).get("holdId").asLong();

        assertThat(chooseStanding(seoyeon, hold, 4, 409).get("code").asString()).isEqualTo("REMAINING_NOT_ENOUGH");
        assertThat(heldCount(saturday)).isZero();
        assertThat(chooseStanding(seoyeon, hold, 3, 200).get("totalPrice").asLong()).isEqualTo(90_000);
        assertThat(heldCount(saturday)).isEqualTo(3);
        assertThat(seoyeon.send("PUT", seatPath(hold, seats.getFirst()), null, 409).get("code").asString())
                .isEqualTo("SEATS_AND_QUANTITY_NOT_MIXED");
        assertThat(heldSeats()).isZero();
        assertThat(chooseStanding(seoyeon, hold, 1, 200).get("tickets")).hasSize(1);
        assertThat(heldCount(saturday)).isEqualTo(1);
        assertThat(chooseStanding(seoyeon, hold, 0, 200).get("tickets")).isEmpty();
        assertThat(heldCount(saturday)).isZero();

        seoyeon.send("PUT", seatPath(hold, seats.getFirst()), null, 200);
        assertThat(chooseStanding(seoyeon, hold, 1, 409).get("code").asString()).isEqualTo("SEATS_AND_QUANTITY_NOT_MIXED");
        assertThat(heldSeats()).isEqualTo(1);
        assertThat(seoyeon.send("PUT", "/api/audience/seat-holds/" + hold + "/quantity", Map.of("zoneId", reserved, "count", 1), 404)
                .get("code").asString()).isEqualTo("INVENTORY_ZONE_NOT_FOUND");
    }

    @Test
    @DisplayName("판매 전이거나 중단한 행사에서는 새로 고를 수 없고, 고르는 사이 중단돼도 더 담지 못한다")
    void notOnSale() throws Exception {
        Browser seoyeon = audience();
        assertThat(seoyeon.send("POST", holdsPath(), Map.of("sessionIds", List.of(saturday)), 409).get("code").asString())
                .isEqualTo("BOOKING_NOT_OPEN");
        openSales();
        long hold = start(seoyeon, saturday).get("holdId").asLong();
        junghoon.send("POST", eventPath + "/sales/pause", Map.of(), 200);

        assertThat(seoyeon.send("PUT", seatPath(hold, seats.getFirst()), null, 409).get("code").asString()).isEqualTo("SALES_PAUSED");
        assertThat(audience().send("POST", holdsPath(), Map.of("sessionIds", List.of(saturday)), 409).get("code").asString())
                .isEqualTo("SALES_PAUSED");
        assertThat(heldSeats()).isZero();
        assertThat(seoyeon.send("POST", "/api/audience/events/" + "x".repeat(32) + "/seat-holds", Map.of("sessionIds", List.of(saturday)), 404)
                .get("code").asString()).isEqualTo("EVENT_NOT_FOUND");
    }

    @Test
    @DisplayName("같은 회차로 다시 들어오면 고른 좌석과 남은 시간이 이어지고, 다른 회차를 고르면 앞의 좌석이 풀린다")
    void resumesOrReplaces() throws Exception {
        openSales();
        Browser seoyeon = audience();
        JsonNode first = start(seoyeon, saturday);
        long hold = first.get("holdId").asLong();
        seoyeon.send("PUT", seatPath(hold, seats.getFirst()), null, 200);
        jdbcTemplate.update("UPDATE seat_hold SET expires_at = now() + interval '3 minutes' WHERE id = ?", hold);

        JsonNode resumed = start(seoyeon, saturday);

        assertThat(resumed.get("holdId").asLong()).isEqualTo(hold);
        assertThat(resumed.get("tickets")).hasSize(1);
        assertThat(resumed.get("secondsLeft").asLong()).isBetween(100L, 180L);

        long other = start(seoyeon, sunday).get("holdId").asLong();

        assertThat(other).isNotEqualTo(hold);
        assertThat(heldSeats()).isZero();
        assertThat(seoyeon.send("GET", "/api/audience/seat-holds/" + hold, null, 409).get("code").asString()).isEqualTo("SEAT_HOLD_REPLACED");
        assertThat(audience().send("GET", "/api/audience/seat-holds/" + other, null, 404).get("code").asString())
                .isEqualTo("SEAT_HOLD_NOT_FOUND");
    }

    @Test
    @DisplayName("한 관객이 두 창에서 동시에 들어와도 선점은 하나다")
    void twoTabs() throws Exception {
        openSales();
        Browser seoyeon = audience();
        seoyeon.csrfToken(holdsPath());

        List<HttpResponse<String>> answers = atOnce(
                () -> seoyeon.exchange("POST", holdsPath(), Map.of("sessionIds", List.of(saturday))),
                () -> seoyeon.exchange("POST", holdsPath(), Map.of("sessionIds", List.of(saturday))));

        assertThat(answers).extracting(HttpResponse::statusCode).containsOnly(200);
        assertThat(count("SELECT count(*) FROM seat_hold WHERE event_id = ?")).isEqualTo(1);
    }

    @Test
    @DisplayName("조기예매가 한 자리 남았으면 첫 자리는 할인가, 둘째 자리는 정가다. 할인 자리를 놓으면 몫을 남은 자리가 이어받고 사용 수는 줄지 않는다")
    void earlyBirdShare() throws Exception {
        addEarlyBirdOfOne();
        openSales();
        Browser seoyeon = audience();
        long hold = start(seoyeon, saturday).get("holdId").asLong();
        assertThat(seoyeon.send("GET", selectionPath(hold), null, 200).get("zones").get(0).get("currentPrice").asLong()).isEqualTo(35_000);

        seoyeon.send("PUT", seatPath(hold, seats.get(0)), null, 200);
        JsonNode two = seoyeon.send("PUT", seatPath(hold, seats.get(1)), null, 200);

        assertThat(two.get("tickets")).extracting(ticket -> ticket.get("price").asLong()).containsExactly(35_000L, 50_000L);
        assertThat(two.get("awaitsRegularPriceConfirmation").asBoolean()).isTrue();
        assertThat(count("SELECT claimed_count FROM early_bird WHERE event_id = ?")).isEqualTo(1);

        JsonNode one = seoyeon.send("DELETE", seatPath(hold, seats.get(0)), null, 200);

        assertThat(one.get("totalPrice").asLong()).isEqualTo(35_000);
        assertThat(one.get("awaitsRegularPriceConfirmation").asBoolean()).isFalse();
        assertThat(count("SELECT claimed_count FROM early_bird WHERE event_id = ?")).isEqualTo(1);
    }

    @Test
    @DisplayName("방금 마감된 조기예매 — [계속]이면 정가로 확정돼 다음 좌석은 묻지 않고, [좌석 취소]면 묻던 좌석만 풀린다")
    void regularPriceAnswer() throws Exception {
        addEarlyBirdOfOne();
        openSales();
        Browser seoyeon = audience();
        long hold = start(seoyeon, saturday).get("holdId").asLong();
        seoyeon.send("PUT", seatPath(hold, seats.get(0)), null, 200);
        seoyeon.send("PUT", seatPath(hold, seats.get(1)), null, 200);

        JsonNode cancelled = seoyeon.send("POST", "/api/audience/seat-holds/" + hold + "/regular-price/cancel", null, 200);

        assertThat(cancelled.get("totalPrice").asLong()).isEqualTo(35_000);
        assertThat(cancelled.get("awaitsRegularPriceConfirmation").asBoolean()).isFalse();
        assertThat(heldSeats()).isEqualTo(1);

        seoyeon.send("PUT", seatPath(hold, seats.get(1)), null, 200);
        JsonNode confirmed = seoyeon.send("POST", "/api/audience/seat-holds/" + hold + "/regular-price/confirm", null, 200);
        assertThat(confirmed.get("totalPrice").asLong()).isEqualTo(85_000);
        assertThat(confirmed.get("awaitsRegularPriceConfirmation").asBoolean()).isFalse();
        assertThat(seoyeon.send("PUT", seatPath(hold, seats.get(2)), null, 200).get("awaitsRegularPriceConfirmation").asBoolean()).isFalse();
        assertThat(count("SELECT claimed_count FROM early_bird WHERE event_id = ?")).isEqualTo(1);
    }

    @Test
    @DisplayName("시간이 끝난 뒤의 요청은 시간 초과로 막히고, 정리 작업이 돌기 전이라도 다른 관객이 그 자리를 바로 잡는다")
    void expiredHold() throws Exception {
        openSales();
        Browser seoyeon = audience();
        long hold = start(seoyeon, saturday).get("holdId").asLong();
        seoyeon.send("PUT", seatPath(hold, seats.getFirst()), null, 200);
        jdbcTemplate.update("UPDATE seat_hold SET expires_at = now() - interval '1 second' WHERE id = ?", hold);

        for (String path : List.of("/seats/" + seats.get(1), "/seats/" + seats.getFirst())) {
            JsonNode refused = seoyeon.send("PUT", "/api/audience/seat-holds/" + hold + path, null, 409);
            assertThat(refused.get("code").asString()).isEqualTo("SEAT_HOLD_EXPIRED");
            assertThat(refused.get("message").asString()).isEqualTo("시간이 초과되어 좌석이 해제되었습니다");
        }
        Browser friend = audience();
        long friendHold = start(friend, saturday).get("holdId").asLong();
        assertThat(friend.send("PUT", seatPath(friendHold, seats.getFirst()), null, 200).get("tickets")).hasSize(1);
        assertThat(seoyeon.send("GET", "/api/audience/seat-holds/" + hold, null, 409).get("code").asString()).isEqualTo("SEAT_HOLD_EXPIRED");
        assertThat(start(seoyeon, saturday).get("tickets")).isEmpty();
    }

    @Test
    @DisplayName("결제 결과를 확인하고 있는 관객의 자리는 시간이 지났어도 다른 관객이 잡지 못하고, 결제창만 열어 두고 간 자리는 잡는다")
    void paymentKeepsSeat() throws Exception {
        openSales();
        Browser seoyeon = audience();
        long hold = start(seoyeon, saturday).get("holdId").asLong();
        chooseStanding(seoyeon, hold, 3, 200);
        requestPayment(seoyeon, hold, null, 201);
        jdbcTemplate.update("UPDATE seat_hold SET expires_at = now() - interval '1 minute' WHERE id = ?", hold);
        jdbcTemplate.update("UPDATE booking SET status = 'NEEDS_CONFIRMATION' WHERE seat_hold_id = ?", hold);
        Browser friend = audience();
        long friendHold = start(friend, saturday).get("holdId").asLong();

        assertThat(chooseStanding(friend, friendHold, 1, 409).get("code").asString()).isEqualTo("REMAINING_NOT_ENOUGH");

        jdbcTemplate.update("UPDATE booking SET status = 'AWAITING_PAYMENT' WHERE seat_hold_id = ?", hold);
        assertThat(chooseStanding(friend, friendHold, 1, 200).get("tickets")).hasSize(1);
        assertThat(heldCount(saturday)).isEqualTo(1);
    }

    @Test
    @DisplayName("묶음권은 고른 회차마다 자리를 잡고, 한 회차라도 모자라면 아무것도 잡지 않는다")
    void bundle() throws Exception {
        List<Long> dates = jdbcTemplate.queryForList("SELECT id FROM event_date WHERE event_id = ? ORDER BY id", Long.class, eventId);
        junghoon.send("POST", eventPath + "/bundle-products", Map.of("name", "2일권", "dateIds", dates, "zoneIds", List.of(standing),
                "discountRate", 10), 201);
        Long bundle = jdbcTemplate.queryForObject("SELECT id FROM bundle_product WHERE event_id = ?", Long.class, eventId);
        openSales();
        Browser seoyeon = audience();
        long hold = seoyeon.send("POST", holdsPath(), Map.of("sessionIds", List.of(sunday, saturday), "bundleProductId", bundle), 200)
                .get("holdId").asLong();

        assertThat(chooseStanding(seoyeon, hold, 2, 200).get("totalPrice").asLong()).isEqualTo(108_000);
        assertThat(heldCount(saturday)).isEqualTo(2);
        assertThat(heldCount(sunday)).isEqualTo(2);

        Browser friend = audience();
        long friendHold = friend.send("POST", holdsPath(), Map.of("sessionIds", List.of(saturday, sunday), "bundleProductId", bundle), 200)
                .get("holdId").asLong();
        JsonNode screen = friend.send("GET", selectionPath(friendHold), null, 200);
        assertThat(screen.get("blocks")).isEmpty();
        assertThat(screen.get("zones")).hasSize(1);
        assertThat(screen.get("zones").get(0).get("remaining").asInt()).isEqualTo(1);
        jdbcTemplate.update("UPDATE quantity_zone_stock SET held_count = 3 WHERE session_id = ?", sunday);

        assertThat(chooseStanding(friend, friendHold, 1, 409).get("code").asString()).isEqualTo("REMAINING_NOT_ENOUGH");
        assertThat(heldCount(saturday)).isEqualTo(2);
        seoyeon.send("POST", holdsPath(), Map.of("sessionIds", List.of(saturday, sunday)), 400);
    }

    @Test
    @DisplayName("선택 화면에는 구역 색 · 가격과 격자 자리만 있고 좌석 번호 표기와 블록 이름은 없다")
    void seatMapHidesNumbers() throws Exception {
        openSales();
        Browser seoyeon = audience();
        long hold = start(seoyeon, saturday).get("holdId").asLong();

        JsonNode screen = seoyeon.send("GET", selectionPath(hold), null, 200);

        assertThat(screen.get("zones")).extracting(zone -> zone.get("name").asString()).containsExactly("R석", "스탠딩");
        assertThat(screen.get("zones").get(0).get("remaining").isNull()).isTrue();
        assertThat(screen.get("zones").get(1).get("remaining").asInt()).isEqualTo(3);
        JsonNode block = screen.get("blocks").get(0);
        assertThat(block.has("name")).isFalse();
        assertThat(block.get("seats")).hasSize(8);
        assertThat(block.get("seats").get(0).propertyNames())
                .containsExactlyInAnyOrder("seatId", "gridRow", "gridColumn", "zoneId", "attribute", "state");
        assertThat(screen.toString()).doesNotContain("1층");
    }

    @Test
    @DisplayName("로그인하지 않은 사람과 운영진은 고를 수 없다")
    void audienceOnly() throws Exception {
        openSales();

        new Browser().send("POST", holdsPath(), Map.of("sessionIds", List.of(saturday)), 401);
        assertThat(junghoon.exchange("POST", holdsPath(), Map.of("sessionIds", List.of(saturday))).statusCode()).isIn(401, 403);
    }
}
