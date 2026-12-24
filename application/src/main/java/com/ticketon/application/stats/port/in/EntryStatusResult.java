package com.ticketon.application.stats.port.in;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * 입장 현황. 이름과 전화번호, 누가 산 표인지는 없다.
 *
 * @param sessions 볼 수 있는 회차. 취소된 회차는 없다
 * @param selected 지금 보는 회차. 회차가 없는 행사면 null
 * @param now      몇 시 기준인지
 */
public record EntryStatusResult(List<Session> sessions, SessionStatus selected, Instant now) {

    public EntryStatusResult {
        sessions = List.copyOf(sessions);
    }

    /** @param startTime 종일형이면 null */
    public record Session(long sessionId, LocalDate date, LocalTime startTime, int dayNumber) {
    }

    /**
     * 한 회차의 숫자와 목록.
     *
     * @param entered              입장한 티켓 수. 다시 들어와도 한 번만 센다
     * @param bookedTickets        이 회차에 들어올 수 있던 예매 티켓
     * @param bookedEntryRate      예매 티켓 중 입장한 비율(%). 팔린 표가 없으면 null
     * @param timelineInterval     막대 하나의 길이
     * @param recordsDeleted       행사가 끝나고 30일이 지나 목록은 지워지고 숫자만 남았는지
     */
    public record SessionStatus(long sessionId, int entered, int bookedTickets, int bookedEntered, Integer bookedEntryRate, int invitedTickets,
            int invitedEntered, int ticketlessEntries, int ticketlessHeadCount, int forced, List<EntranceCount> entrances,
            Duration timelineInterval, List<TimelineBar> timeline, List<Forced> forcedEntries, List<Ticketless> ticketlessList,
            boolean recordsDeleted) {
    }

    public record EntranceCount(long entranceId, String name, int entered) {
    }

    public record TimelineBar(Instant startsAt, int entered) {
    }

    /** @param ticketLabel "R석 12열 7번"처럼 구역과 좌석 */
    public record Forced(Instant enteredAt, String entranceName, String ticketLabel) {
    }

    public record Ticketless(Instant enteredAt, String entranceName, int headCount, String reason, String staffNickname) {
    }
}
