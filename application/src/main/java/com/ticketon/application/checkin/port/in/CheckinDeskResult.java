package com.ticketon.application.checkin.port.in;

import com.ticketon.application.event.port.in.EntranceResult;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Objects;

/**
 * 검표 화면의 머리와 입구 선택에 보일 것. 입장 누계는 넣지 않는다 — 주최자 화면에서만 본다(docs/10).
 *
 * @param idCheckRequired    연령 제한 행사라 "신분증 확인"을 띄우는지
 * @param staff              운영진이 연 화면인지 — [티켓 없이 입장 처리]가 있다
 * @param session            지금 검표할 회차. 없으면 null
 * @param selectedEntranceId 이 기기가 고른 입구. 고르지 않았거나 지워졌으면 null
 */
public record CheckinDeskResult(String eventTitle, boolean idCheckRequired, boolean staff, Session session, List<EntranceResult> entrances,
        Long selectedEntranceId) {

    public CheckinDeskResult {
        Objects.requireNonNull(eventTitle, "eventTitle");
        entrances = List.copyOf(entrances);
    }

    /**
     * @param startTime      종일형이면 null
     * @param dayNumber      행사의 며칠째인지(1부터)
     * @param dayCount       행사가 모두 며칠인지
     * @param checkinOpensAt 검표가 열리는 시각
     */
    public record Session(LocalDate date, LocalTime startTime, int dayNumber, int dayCount, Instant checkinOpensAt) {
    }
}
