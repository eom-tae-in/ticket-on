package com.ticketon.application.admin.query;

import com.ticketon.domain.event.EventStatus;
import com.ticketon.domain.event.EventVisibility;
import java.time.LocalDate;

/**
 * 관리자 행사 목록의 한 줄.
 *
 * @param genreName "기타"를 고르고 적은 장르. 정식 카테고리면 null
 * @param takenDown 관리자가 페이지를 내렸는지
 * @param firstDate 첫 날짜. 정하지 않은 작성 중 행사면 null
 */
public record ListedEvent(long eventId, String publicAddress, String title, long organizerId, String organizerName, EventStatus status,
        EventVisibility visibility, String genreName, boolean takenDown, LocalDate firstDate, LocalDate lastDate) {
}
