package com.ticketon.domain.checkin;

import com.ticketon.common.KoreanTime;
import com.ticketon.domain.ticket.TicketCancellationReason;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.stream.Collectors;

/**
 * 스캔 판정 — 결과와 화면에 그대로 나가는 문구(docs/10 "결과 화면 — 무엇이 뜨나"). 이름은 어디에도 없다.
 *
 * @param result    결과
 * @param title     큰 문구
 * @param message   그 아래 한 줄. 없으면 null
 * @param sessionId 들어가려는 회차 — 정상과 이미 입장에만 있다. 없으면 null
 */
public record EntryJudgement(EntryResult result, String title, String message, Long sessionId) {

    private static final DateTimeFormatter KOREAN_DATE = DateTimeFormatter.ofPattern("M월 d일", Locale.KOREAN);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.KOREAN);
    private static final List<String> ORDINALS = List.of("첫", "두", "세", "네", "다섯", "여섯", "일곱", "여덟", "아홉", "열");

    public EntryJudgement {
        Objects.requireNonNull(result, "result");
        Objects.requireNonNull(title, "title");
        if ((result == EntryResult.ADMITTED || result == EntryResult.ALREADY_ENTERED) != (sessionId != null)) {
            throw new IllegalArgumentException("들어갈 회차는 정상과 이미 입장에만 있습니다: " + result);
        }
    }

    public CheckinSignal signal() {
        return result.signal();
    }

    /** 입장을 기록할 회차 — 정상이거나, 경고를 보고 그래도 들여보낼 때. */
    public OptionalLong entrySessionId() {
        return sessionId == null ? OptionalLong.empty() : OptionalLong.of(sessionId);
    }

    /** 경고를 보고도 [그래도 입장 처리]로 들여보낼 수 있는지. */
    public boolean canForce() {
        return result == EntryResult.ALREADY_ENTERED;
    }

    /** [그래도 입장 처리]를 눌러 들여보냈다. */
    public EntryJudgement forced() {
        if (!canForce()) {
            throw new IllegalStateException("그래도 입장 처리는 이미 입장한 티켓에만 합니다: " + result);
        }
        return new EntryJudgement(EntryResult.ADMITTED, "입장 처리했습니다", null, sessionId);
    }

    /** @param entryNumber 그 회차에 몇 번째로 들어가는지. 재입장이 켜져 있을 때만 2 이상이다 */
    static EntryJudgement admitted(long sessionId, int entryNumber) {
        return new EntryJudgement(EntryResult.ADMITTED, entryNumber == 1 ? "입장 확인" : ordinal(entryNumber) + " 번째 입장", null, sessionId);
    }

    static EntryJudgement alreadyEntered(long sessionId, PastEntry firstEntry) {
        return new EntryJudgement(EntryResult.ALREADY_ENTERED, "이미 입장한 티켓", "최초 입장 " + timeOf(firstEntry.enteredAt()) + " · "
                + firstEntry.entranceName(), sessionId);
    }

    static EntryJudgement wrongDate(List<LocalDate> ticketDates) {
        String dates = ticketDates.stream().map(KOREAN_DATE::format).collect(Collectors.joining(" · "));
        return blocked(EntryResult.WRONG_SESSION, "다른 날짜 티켓", "이 티켓은 " + dates + " 입장분입니다");
    }

    /** 오늘 티켓인데 그 회차가 끝났다. */
    static EntryJudgement endedToday(Optional<LocalTime> startTime) {
        return startTime.map(time -> blocked(EntryResult.WRONG_SESSION, "다른 회차 티켓", "이 티켓은 " + TIME.format(time) + " 회차 입장분입니다"))
                .orElseGet(() -> blocked(EntryResult.WRONG_SESSION, "입장이 끝났습니다", "오늘 마지막 입장 시각이 지났습니다"));
    }

    static EntryJudgement notOpenYet(Instant opensAt) {
        return blocked(EntryResult.NOT_OPEN_YET, "아직 입장 시간이 아닙니다", "입장 가능: " + timeOf(opensAt) + "부터");
    }

    static EntryJudgement cancelledTicket(TicketCancellationReason reason) {
        return reason == TicketCancellationReason.INVITATION_RECALLED
                ? blocked(EntryResult.CANCELLED_TICKET, "회수된 초대권입니다", null)
                : blocked(EntryResult.CANCELLED_TICKET, "취소된 티켓입니다", reason.label());
    }

    static EntryJudgement cancelledSession() {
        return blocked(EntryResult.CANCELLED_SESSION, "취소된 회차입니다", null);
    }

    static EntryJudgement refundedDay() {
        return blocked(EntryResult.REFUNDED_DAY, "환불받은 날짜입니다", null);
    }

    static EntryJudgement reissuedQr() {
        return blocked(EntryResult.REISSUED_QR, "재발행으로 바뀐 QR입니다", "관객 폰에서 새 QR을 열거나 수동 검색하세요");
    }

    static EntryJudgement wrongEvent() {
        return blocked(EntryResult.WRONG_EVENT, "이 행사의 티켓이 아닙니다", null);
    }

    static EntryJudgement unknownQr() {
        return blocked(EntryResult.UNKNOWN_QR, "확인할 수 없는 QR입니다", "수동 검색하세요");
    }

    private static EntryJudgement blocked(EntryResult result, String title, String message) {
        return new EntryJudgement(result, title, message, null);
    }

    private static String ordinal(int number) {
        return number <= ORDINALS.size() ? ORDINALS.get(number - 1) : String.valueOf(number);
    }

    private static String timeOf(Instant instant) {
        return TIME.format(KoreanTime.toDateTime(instant));
    }
}
