package com.ticketon.application.event.query;

import java.util.List;

/**
 * 공개 목록의 한 쪽.
 *
 * @param totalCount 조건에 맞는 행사 전체의 수
 */
public record PublicEventPage(List<PublicEventSummary> events, int totalCount) {

    public PublicEventPage {
        events = List.copyOf(events);
    }
}
