package com.ticketon.domain.checkin;

import static com.ticketon.domain.checkin.CheckinFixtures.EVENT_ID;
import static com.ticketon.domain.checkin.CheckinFixtures.MARCH_14_15H;
import static com.ticketon.domain.checkin.CheckinFixtures.MARCH_14_19H;
import static com.ticketon.domain.checkin.CheckinFixtures.MARCH_15_15H;
import static com.ticketon.domain.checkin.CheckinFixtures.MAY_3;
import static com.ticketon.domain.checkin.CheckinFixtures.MAY_4;
import static com.ticketon.domain.checkin.CheckinFixtures.MAY_5;
import static com.ticketon.domain.checkin.CheckinFixtures.event;
import static com.ticketon.domain.checkin.CheckinFixtures.festival;
import static com.ticketon.domain.checkin.CheckinFixtures.march;
import static com.ticketon.domain.checkin.CheckinFixtures.may;
import static com.ticketon.domain.checkin.CheckinFixtures.play;
import static com.ticketon.domain.checkin.CheckinFixtures.ticket;
import static org.assertj.core.api.Assertions.assertThat;

import com.ticketon.domain.event.EventSchedule;
import com.ticketon.domain.event.EventStatus;
import com.ticketon.domain.event.ReentrySetting;
import com.ticketon.domain.ticket.QrKey;
import com.ticketon.domain.ticket.Ticket;
import com.ticketon.domain.ticket.TicketCancellationReason;
import com.ticketon.domain.ticket.TicketParentNumber;
import java.time.Instant;
import java.util.List;
import java.util.OptionalLong;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("스캔 판정 (docs/10 \"결과 화면 — 무엇이 뜨나\", docs/14)")
class EntryJudgeTest {

    @Test
    @DisplayName("정상 — 검표가 열린 회차의 티켓은 통과한다")
    void admitted() {
        EntryJudgement judgement = judge(play(), ticket(MARCH_14_19H), march(14, 18, 0));

        assertJudgement(judgement, EntryResult.ADMITTED, CheckinSignal.PASS, "입장 확인", null);
        assertThat(judgement.entrySessionId()).hasValue(MARCH_14_19H);
    }

    @Test
    @DisplayName("이미 입장 — 최초 입장 시각과 입구로 경고하고, 그래도 들여보낼 수 있다")
    void alreadyEntered() {
        EntryJudgement judgement = judge(play(), ticket(MARCH_14_19H), march(14, 19, 10), entry(MARCH_14_19H, march(14, 19, 4), "정문"),
                entry(MARCH_14_19H, march(14, 19, 8), "옆문"));

        assertJudgement(judgement, EntryResult.ALREADY_ENTERED, CheckinSignal.WARNING, "이미 입장한 티켓", "최초 입장 19:04 · 정문");
        assertThat(judgement.canForce()).isTrue();
        assertJudgement(judgement.forced(), EntryResult.ADMITTED, CheckinSignal.PASS, "입장 처리했습니다", null);
        assertThat(judgement.forced().entrySessionId()).hasValue(MARCH_14_19H);
    }

    @Test
    @DisplayName("재입장을 켰으면 중복 스캔도 두 번째 입장으로 통과한다")
    void reentry() {
        EntryJudge judge = new EntryJudge(event(EventStatus.SALES_CLOSED, ReentrySetting.ALLOWED), play());

        EntryJudgement judgement = judge.judge(found(ticket(MARCH_14_19H), entry(MARCH_14_19H, march(14, 19, 4), "정문")), march(14, 19, 40));

        assertJudgement(judgement, EntryResult.ADMITTED, CheckinSignal.PASS, "두 번째 입장", null);
    }

    @Test
    @DisplayName("입장 시간 전 — 18:00에 열리는 검표를 17:59에 찍으면 막는다. 같은 날 낮 회차가 검표 중이어도 같다")
    void notOpenYet() {
        assertJudgement(judge(play(), ticket(MARCH_14_19H), march(14, 17, 59)), EntryResult.NOT_OPEN_YET, CheckinSignal.BLOCK,
                "아직 입장 시간이 아닙니다", "입장 가능: 18:00부터");
        assertThat(judge(play(), ticket(MARCH_14_19H), march(14, 14, 30)).message()).isEqualTo("입장 가능: 18:00부터");
    }

    @Test
    @DisplayName("다른 날짜 — 내일 표와 어제 표는 표의 날짜를 알려 주고 막는다")
    void wrongDate() {
        assertJudgement(judge(play(), ticket(MARCH_15_15H), march(14, 18, 30)), EntryResult.WRONG_SESSION, CheckinSignal.BLOCK, "다른 날짜 티켓",
                "이 티켓은 3월 15일 입장분입니다");
        assertThat(judge(play(), ticket(MARCH_14_19H), march(15, 14, 0)).message()).isEqualTo("이 티켓은 3월 14일 입장분입니다");
        assertThat(judge(festival(), ticket(MAY_3, MAY_5), may(4, 13, 0)).message()).isEqualTo("이 티켓은 5월 3일 · 5월 5일 입장분입니다");
    }

    @Test
    @DisplayName("끝난 회차 — 낮 회차 표를 저녁에 찍으면 그 회차가 아니라고 막는다")
    void endedSession() {
        assertThat(judge(play(), ticket(MARCH_14_15H), march(14, 17, 0)).result()).isEqualTo(EntryResult.ADMITTED);
        assertJudgement(judge(play(), ticket(MARCH_14_15H), march(14, 17, 1)), EntryResult.WRONG_SESSION, CheckinSignal.BLOCK, "다른 회차 티켓",
                "이 티켓은 15:00 회차 입장분입니다");
        assertThat(judge(festival(), ticket(MAY_4), may(4, 22, 1)).title()).isEqualTo("입장이 끝났습니다");
    }

    @Test
    @DisplayName("종료 시각을 비운 회차는 그날 자정까지 늦게 온 관객을 받는다")
    void unknownEnd() {
        assertThat(judge(play(), ticket(MARCH_14_19H), march(14, 23, 30)).result()).isEqualTo(EntryResult.ADMITTED);
    }

    @Test
    @DisplayName("3일권 — 첫날 들어간 뒤 같은 날 다시 찍으면 경고, 다음 날은 정상이다")
    void bundle() {
        Ticket pass = ticket(MAY_3, MAY_4, MAY_5);
        PastEntry firstDay = entry(MAY_3, may(3, 12, 41), "정문");

        assertThat(judge(festival(), pass, may(3, 15, 0), firstDay).result()).isEqualTo(EntryResult.ALREADY_ENTERED);
        assertThat(judge(festival(), pass, may(4, 12, 0), firstDay).entrySessionId()).hasValue(MAY_4);
    }

    @Test
    @DisplayName("묶음권의 취소된 날과 포기한 날은 그날만 막고 다른 날은 정상이다")
    void unusableDays() {
        Ticket pass = ticket(MAY_3, MAY_4, MAY_5);
        pass.forfeitSession(MAY_5, march(20, 10, 0));

        assertJudgement(judge(festival(MAY_3), pass, may(3, 13, 0)), EntryResult.CANCELLED_SESSION, CheckinSignal.BLOCK, "취소된 회차입니다", null);
        assertThat(judge(festival(MAY_3), pass, may(4, 13, 0)).result()).isEqualTo(EntryResult.ADMITTED);
        assertJudgement(judge(festival(), pass, may(5, 13, 0)), EntryResult.REFUNDED_DAY, CheckinSignal.BLOCK, "환불받은 날짜입니다", null);
    }

    @Test
    @DisplayName("취소된 티켓 — 사유를 함께 보이고, 회수된 초대권은 따로 말한다. 날짜가 달라도 취소가 먼저다")
    void cancelled() {
        Ticket cancelled = ticket(MARCH_15_15H);
        cancelled.cancel(TicketCancellationReason.SESSION_CANCELLED, march(5, 10, 0));
        Ticket recalled = Ticket.issueForInvitation(55L, TicketParentNumber.of("5521"), 1, 4L, OptionalLong.empty(), List.of(MARCH_14_19H),
                QrKey.issue("I".repeat(QrKey.LENGTH)));
        recalled.cancel(TicketCancellationReason.INVITATION_RECALLED, march(5, 10, 0));

        assertJudgement(judge(play(), cancelled, march(14, 18, 30)), EntryResult.CANCELLED_TICKET, CheckinSignal.BLOCK, "취소된 티켓입니다", "회차 취소");
        assertJudgement(judge(play(), recalled, march(14, 18, 30)), EntryResult.CANCELLED_TICKET, CheckinSignal.BLOCK, "회수된 초대권입니다", null);
    }

    @Test
    @DisplayName("재발행 전 QR, 다른 행사의 QR, 알 수 없는 QR")
    void otherQrs() {
        EntryJudge judge = new EntryJudge(event(EventStatus.SALES_CLOSED), play());
        Instant now = march(14, 18, 30);

        assertJudgement(judge.judge(new ScannedQr.Reissued(), now), EntryResult.REISSUED_QR, CheckinSignal.WARNING, "재발행으로 바뀐 QR입니다",
                "관객 폰에서 새 QR을 열거나 수동 검색하세요");
        assertThat(judge.judge(new ScannedQr.Reissued(), now).canForce()).isFalse();
        assertJudgement(judge.judge(new ScannedQr.Found(ticket(MARCH_14_19H), 8L, List.of()), now), EntryResult.WRONG_EVENT, CheckinSignal.BLOCK,
                "이 행사의 티켓이 아닙니다", null);
        assertJudgement(judge.judge(new ScannedQr.Unknown(), now), EntryResult.UNKNOWN_QR, CheckinSignal.BLOCK, "확인할 수 없는 QR입니다",
                "수동 검색하세요");
    }

    private static EntryJudgement judge(EventSchedule schedule, Ticket ticket, Instant now, PastEntry... entries) {
        return new EntryJudge(event(EventStatus.SALES_CLOSED), schedule).judge(found(ticket, entries), now);
    }

    private static ScannedQr found(Ticket ticket, PastEntry... entries) {
        return new ScannedQr.Found(ticket, EVENT_ID, List.of(entries));
    }

    private static PastEntry entry(long sessionId, Instant enteredAt, String entranceName) {
        return new PastEntry(sessionId, enteredAt, entranceName);
    }

    private static void assertJudgement(EntryJudgement judgement, EntryResult result, CheckinSignal signal, String title, String message) {
        assertThat(judgement.result()).isEqualTo(result);
        assertThat(judgement.signal()).isEqualTo(signal);
        assertThat(judgement.title()).isEqualTo(title);
        assertThat(judgement.message()).isEqualTo(message);
    }
}
