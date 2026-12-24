package com.ticketon.domain.checkin;

import static com.ticketon.domain.checkin.CheckinFixtures.MARCH_14_15H;
import static com.ticketon.domain.checkin.CheckinFixtures.MARCH_14_19H;
import static com.ticketon.domain.checkin.CheckinFixtures.MARCH_15_15H;
import static com.ticketon.domain.checkin.CheckinFixtures.MAY_3;
import static com.ticketon.domain.checkin.CheckinFixtures.MAY_4;
import static com.ticketon.domain.checkin.CheckinFixtures.MAY_5;
import static com.ticketon.domain.checkin.CheckinFixtures.festival;
import static com.ticketon.domain.checkin.CheckinFixtures.play;
import static com.ticketon.domain.checkin.CheckinFixtures.seatTicket;
import static com.ticketon.domain.checkin.CheckinFixtures.ticket;
import static org.assertj.core.api.Assertions.assertThat;

import com.ticketon.domain.event.EventSchedule;
import com.ticketon.domain.event.SeatLabel;
import com.ticketon.domain.event.ZoneName;
import com.ticketon.domain.ticket.Ticket;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("검표 화면의 티켓 표시 (docs/10 \"검표 화면\")")
class CheckinTicketFaceTest {

    private static final ZoneName STANDING = ZoneName.of("스탠딩A");

    @Test
    @DisplayName("지정석은 좌석을 크게, 구역과 회차를 작게 보인다")
    void seat() {
        assertThat(CheckinTicketFace.of(seatTicket(MARCH_14_19H), play(), MARCH_14_19H, ZoneName.of("R석"),
                Optional.of(new SeatLabel("1층 12열 7번")))).isEqualTo(new CheckinTicketFace("1층 12열 7번", "R석 · 3/14 19:00"));
    }

    @Test
    @DisplayName("수량형은 구역과 티켓 번호를 크게 보인다")
    void quantity() {
        assertThat(face(ticket(MARCH_14_19H), play(), MARCH_14_19H)).isEqualTo(new CheckinTicketFace("스탠딩A · 0091-2", "3/14 19:00"));
    }

    @Test
    @DisplayName("묶음권은 그 날의 회차와 며칠째인지를 보인다. 건너뛴 날은 이어 쓰지 않는다")
    void bundle() {
        assertThat(face(ticket(MAY_3, MAY_4, MAY_5), festival(), MAY_4))
                .isEqualTo(new CheckinTicketFace("스탠딩A · 5/4 입장분", "3일권 (5/3~5/5) · 2일차"));
        assertThat(face(ticket(MAY_3, MAY_5), festival(), MAY_5)).isEqualTo(new CheckinTicketFace("스탠딩A · 5/5 입장분", "2일권 (5/3, 5/5) · 2일차"));
        assertThat(face(ticket(MARCH_14_15H, MARCH_15_15H), play(), MARCH_14_15H))
                .isEqualTo(new CheckinTicketFace("스탠딩A · 3/14 15-17시 입장분", "2일권 (3/14~3/15) · 1일차"));
    }

    private static CheckinTicketFace face(Ticket ticket, EventSchedule schedule, long sessionId) {
        return CheckinTicketFace.of(ticket, schedule, sessionId, STANDING, Optional.empty());
    }
}
