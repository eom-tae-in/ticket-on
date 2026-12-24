package com.ticketon.application.event.query;

import com.ticketon.domain.event.EventPoster;
import java.time.LocalDate;

/**
 * 주최자 페이지의 행사 하나.
 *
 * @param poster    없으면 null
 * @param firstDate 취소되지 않은 첫 회차의 날짜
 * @param past      지난 행사인지 — 행사 종료 · 정산 완료
 */
public record OrganizerPageEvent(String publicAddress, String title, EventPoster poster, LocalDate firstDate, LocalDate lastDate,
        String venueName, boolean past) {
}
