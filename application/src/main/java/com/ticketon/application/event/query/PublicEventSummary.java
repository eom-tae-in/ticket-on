package com.ticketon.application.event.query;

import com.ticketon.domain.event.EventPoster;
import com.ticketon.domain.event.EventType;
import java.time.LocalDate;
import java.util.Objects;

/**
 * 공개 목록의 카드 한 장.
 *
 * @param publicAddress 행사 페이지 주소에 쓰는 값. 행사 id는 관객 쪽에 내보내지 않는다
 * @param firstDate     취소하지 않은 회차의 첫 날짜
 * @param lastDate      취소하지 않은 회차의 마지막 날짜
 * @param badge         붙일 배지. 없으면 null
 */
public record PublicEventSummary(String publicAddress, String title, EventType type, EventPoster poster, LocalDate firstDate,
        LocalDate lastDate, String venueName, String organizerName, PublicEventBadge badge) {

    public PublicEventSummary {
        Objects.requireNonNull(publicAddress, "publicAddress");
        Objects.requireNonNull(title, "title");
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(firstDate, "firstDate");
        Objects.requireNonNull(lastDate, "lastDate");
        Objects.requireNonNull(venueName, "venueName");
        Objects.requireNonNull(organizerName, "organizerName");
    }
}
