package com.ticketon.domain.eventchange;

import com.ticketon.domain.event.EventBasicInformation;
import com.ticketon.domain.event.Venue;
import com.ticketon.domain.organizer.ExternalLink;
import java.util.Objects;
import java.util.Optional;

/**
 * 장소를 바꾸는 일. 상세 안내("지하 1층")와 지도 링크는 옛 장소의 것이라 함께 바꾼다 — 비워 두면 지운다.
 *
 * @param before       신청할 때의 장소
 * @param after        새 장소
 * @param venueDetails 새 장소의 상세 안내. 없으면 null
 * @param mapLink      새 장소의 지도 링크. 없으면 null
 */
public record VenueMove(Venue before, Venue after, String venueDetails, ExternalLink mapLink) {

    public VenueMove {
        Objects.requireNonNull(before, "before");
        Objects.requireNonNull(after, "after");
        venueDetails = Optional.ofNullable(venueDetails).map(String::strip).filter(details -> !details.isEmpty()).orElse(null);
    }

    /** 새 장소로 바꾼 기본 정보 — 제목과 소개는 그대로다. */
    public EventBasicInformation applyTo(EventBasicInformation current) {
        return new EventBasicInformation(current.title(), current.type(), current.category(), current.introduction(), after, venueDetails, mapLink,
                current.publicContact());
    }
}
