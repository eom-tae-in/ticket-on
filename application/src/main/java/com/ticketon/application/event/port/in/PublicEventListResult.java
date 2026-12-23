package com.ticketon.application.event.port.in;

import com.ticketon.application.event.query.PublicEventBadge;
import com.ticketon.domain.event.EventType;
import java.time.LocalDate;
import java.util.List;

/**
 * 공개 행사 목록의 한 쪽.
 *
 * @param totalCount 조건에 맞는 행사 전체의 수
 * @param hasNext    다음 쪽이 있는지
 */
public record PublicEventListResult(List<PublicEvent> events, int totalCount, boolean hasNext) {

    public PublicEventListResult {
        events = List.copyOf(events);
    }

    /**
     * @param posterUrl 포스터의 공개 주소. 없으면 null
     * @param badge     붙일 배지. 없으면 null
     */
    public record PublicEvent(String publicAddress, String title, EventType type, String posterUrl, LocalDate firstDate, LocalDate lastDate,
            String venueName, String organizerName, PublicEventBadge badge) {
    }
}
